package com.armsx2.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.drawscope.translate
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.GameInfo
import com.armsx2.i18n.str
import com.armsx2.ui.common.GameCoverArt

// The "PS2 clássico" palette.
private val Night = Color(0xFF050B1C)
private val Navy = Color(0xFF0C1730)
private val Blue = Color(0xFF8CC0FF)
private val Ink = Color(0xFFEAF2FF)
private val Ink2 = Color(0xFFA9BBDA)
private val Hair = Color(0xFF7FB3FF).copy(alpha = 0.22f)

/**
 * Library "Vitrine" (owner's design in the editor, 11/12), laid out like a console screen that does
 * NOT scroll as a page:
 *  - the selected game's ART fills the top of the screen, edge to edge, with no frame, and fades into
 *    the screen; it is tinted towards the art's own colour from the bottom and the left (the side the
 *    text is on), and the screen's background continues in that colour (HomeScreen);
 *  - over the art: the title, the YEAR · GENRE · REGION as small glass tags (a tap filters the
 *    collection by it, again clears), the synopsis (3 lines at most) and the studio;
 *  - the memory card drawer (MemoryCardDock): the console's two slots with the cards that are in them;
 *    a tap opens the memory card manager;
 *  - the collection in a frosted glass panel — the only thing that scrolls — with the library's tools
 *    small in its title row (the top toolbar is gone, owner's request).
 *
 * Everything shown is real: year and genre from the offline Wikidata indexes (GameGenre), region from
 * the GameDB, synopsis and studio from GameAbout, cards and slots from the cards folder and the core's
 * settings. A missing figure leaves its tag out.
 */
@Composable
internal fun LibraryShowcase(
    games: List<GameInfo>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onOpen: (GameInfo) -> Unit,
    onPlay: (GameInfo) -> Unit,
    onDetails: (GameInfo) -> Unit,
    filters: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    tools: @Composable () -> Unit = {},
    years: List<Int> = emptyList(),
    hasNoYear: Boolean = false,
    yearFilter: Int? = null,
    poolCount: Int = games.size,
    stopCounts: Map<Int, Int> = emptyMap(),
    sort: HomeSort = HomeSort.Title,
    onYear: (Int?) -> Unit = {},
    onSearch: () -> Unit = {},
    onSort: () -> Unit = {},
) {
    if (games.isEmpty()) return
    val context = LocalContext.current
    val sel = selectedIndex.coerceIn(0, games.lastIndex)
    val game = games[sel]
    // The tag filter (owner's choice: a tag filters the collection). Applies to the collection only;
    // the presentation keeps showing the selected game.
    var filter by remember { androidx.compose.runtime.mutableStateOf<ShowcaseFilter?>(null) }
    val shown = remember(games, filter) {
        val f = filter
        if (f == null) games.indices.toList() else games.indices.filter { f.matches(context, games[it]) }
    }
    val onTag: (ShowcaseFilter) -> Unit = { t -> filter = if (filter == t) null else t }
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight && maxWidth >= 560.dp
        val navBottom = androidx.compose.foundation.layout.WindowInsets.navigationBars
            .asPaddingValues().calculateBottomPadding()
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(0.55f).fillMaxHeight()) {
                    Hero(game, filter, onTag, onOpen, wide = true, Modifier.fillMaxSize())
                }
                Column(Modifier.weight(0.45f).fillMaxHeight().padding(top = 10.dp, end = 12.dp, bottom = 8.dp + navBottom)) {
                    Collection(games, shown, sel, filter, { filter = null }, onSelect, onOpen, onDetails, tools, Modifier.weight(1f).fillMaxWidth())
                }
            }
        } else {
            // The approved phone layout (owner, 16/12): year rail, three-column grid, console panel.
            YearGridLibrary(games, sel, years, hasNoYear, yearFilter, poolCount, stopCounts, sort, onYear, onSelect, onOpen, onPlay, onDetails, onSearch, onSort)

        }
    }
}

/** A tag the collection can be filtered by. */
internal sealed interface ShowcaseFilter {
    fun matches(context: android.content.Context, g: GameInfo): Boolean
    data class Year(val year: Int) : ShowcaseFilter {
        override fun matches(context: android.content.Context, g: GameInfo) = com.armsx2.ui.nexus.GameGenre.yearOf(context, g.serial) == year
    }
    data class Genre(val family: com.armsx2.ui.nexus.GameGenre.Family) : ShowcaseFilter {
        override fun matches(context: android.content.Context, g: GameInfo) = com.armsx2.ui.nexus.GameGenre.of(context, g.serial) == family
    }
    data class Region(val region: String) : ShowcaseFilter {
        override fun matches(context: android.content.Context, g: GameInfo) = g.region == region
    }
}

@Composable
private fun Hero(
    game: GameInfo,
    filter: ShowcaseFilter?,
    onTag: (ShowcaseFilter) -> Unit,
    onOpen: (GameInfo) -> Unit,
    wide: Boolean,
    modifier: Modifier,
) {
    AnimatedContent(
        targetState = game,
        transitionSpec = { fadeIn(tween(380)) togetherWith fadeOut(tween(220)) },
        contentKey = { it.uri },
        modifier = modifier,
        label = "showcase-hero",
    ) { g -> ShowcaseHero(g, wide, filter, onTag, onOpen) }
}

/** The drawer, with the real slots: which of the two hold a card (core settings + the cards folder). */
@Composable
private fun ShowcaseDock(modifier: Modifier) {
    val context = LocalContext.current
    val info by androidx.compose.runtime.produceState<DockInfo?>(null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { readDock(context) }.getOrNull() }
    }
    // The PS2's front with the two cards in their slots (owner's choice "2", 12/12).
    com.armsx2.ui.nexus.Ps2FrontDock(
        slots = info?.slots ?: listOf(com.armsx2.ui.nexus.DockSlot(false), com.armsx2.ui.nexus.DockSlot(false)),
        modifier = modifier,
        onClick = { com.armsx2.navigation.UiNavigator.openFrom(com.armsx2.navigation.AppRoute.MemoryCardManager()) },
    )
}

private class DockInfo(val cards: Int, val slots: List<com.armsx2.ui.nexus.DockSlot>)

private fun readDock(context: android.content.Context): DockInfo {
    val dir = com.armsx2.MemoryCardBackup.cardsDir(context)
    val files = dir.listFiles().orEmpty().filter { f -> (f.isFile && f.name.endsWith(".ps2", ignoreCase = true)) || f.isDirectory }
    val sys = com.armsx2.config.ConfigStore.loadGlobal().system
    fun slot(enabled: Boolean, name: String): com.armsx2.ui.nexus.DockSlot {
        val f = files.firstOrNull { it.name.equals(name, ignoreCase = true) }
        return if (enabled && f != null) com.armsx2.ui.nexus.DockSlot(true, com.armsx2.ui.nexus.memoryCardCapacity(f))
        else com.armsx2.ui.nexus.DockSlot(false)
    }
    return DockInfo(
        files.size,
        listOf(slot(sys.memoryCardSlot1Enabled, sys.memoryCardSlot1Filename), slot(sys.memoryCardSlot2Enabled, sys.memoryCardSlot2Filename)),
    )
}

/**
 * The collection, in a frosted glass panel: its title, the count (of the filter, when one is on, with
 * the filter's tag to clear it), the library's tools, and the covers in a vertical grid that scrolls
 * on its own and fades out at its top and bottom edges. Columns follow the width; the pad's Up/Down
 * step is told the real column count.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Collection(
    games: List<GameInfo>,
    shown: List<Int>,
    sel: Int,
    filter: ShowcaseFilter?,
    onClearFilter: () -> Unit,
    onSelect: (Int) -> Unit,
    onOpen: (GameInfo) -> Unit,
    onDetails: (GameInfo) -> Unit,
    tools: @Composable () -> Unit,
    modifier: Modifier,
) {
    // One body with the screen (owner's request, 11/12): no panel round the collection, it sits on
    // the same background and fades at its edges.
    Column(
        modifier
    ) {
        // The collection's title on a slim shelf (owner's layout, 12/12): marker, title, count, and the
        // two memory card slots at its end.
        val context = LocalContext.current
        val dock by androidx.compose.runtime.produceState<DockInfo?>(null) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { readDock(context) }.getOrNull() }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp).padding(top = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF7FB3FF).copy(alpha = 0.10f), Color(0xFF0C1730).copy(alpha = 0.55f))))
                .border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF7FB3FF)))
            Spacer(Modifier.width(8.dp))
            // Title on its own line and the count under it, so neither is ever cut by the slots (owner, 12/12).
            Column(Modifier.weight(1f)) {
                Text(str("nexus.showcase.collection"), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Ink, maxLines = 1,
                    softWrap = false, overflow = TextOverflow.Visible)
                Text(
                    str("nexus.showcase.count").format(shown.size.toString().padStart(2, '0')).uppercase(),
                    fontSize = 10.sp, letterSpacing = 2.sp, color = Ink2, maxLines = 1,
                )
            }
            if (filter != null) {
                Text(
                    "${filterLabel(filter)}  ×",
                    fontSize = 11.sp, color = Night, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.clip(CircleShape).background(Blue).clickable { onClearFilter() }.padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Spacer(Modifier.width(10.dp))
            com.armsx2.ui.nexus.MemoryCardShelfSlots(
                slots = dock?.slots ?: listOf(com.armsx2.ui.nexus.DockSlot(false), com.armsx2.ui.nexus.DockSlot(false)),
                onClick = { com.armsx2.navigation.UiNavigator.openFrom(com.armsx2.navigation.AppRoute.MemoryCardManager()) },
            )
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val gap = 10.dp
            val minCover = 92.dp
            // Three covers a row, as in the owner's layout; more only where the pane is much wider.
            val cols = ((maxWidth + gap) / (minCover + gap)).toInt().coerceIn(3, 8).let { if (maxWidth < 520.dp) 3 else it }
            LaunchedEffect(cols) { HomeInputController.setColumnCount(cols) }
            val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            // Keep the picked cover in view (pad or touch) — only the grid moves, never the page.
            LaunchedEffect(sel, shown) {
                val pos = shown.indexOf(sel)
                if (pos < 0) return@LaunchedEffect
                val vis = gridState.layoutInfo.visibleItemsInfo
                val inView = vis.any { it.index == pos && it.offset.y >= 0 &&
                    it.offset.y + it.size.height <= gridState.layoutInfo.viewportEndOffset }
                if (!inView) runCatching { gridState.animateScrollToItem(pos) }
            }
            val ratio = if (com.armsx2.CoverArtStyle.use3d.value) 0.646f else 0.72f
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(cols),
                state = gridState,
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 22.dp),
                modifier = Modifier.fillMaxSize()
                    // Covers fade out at the panel's edges instead of being cut.
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val top = 14.dp.toPx() / size.height
                        val bottom = 1f - 28.dp.toPx() / size.height
                        drawRect(
                            Brush.verticalGradient(0f to Color.Transparent, top to Color.Black, bottom to Color.Black, 1f to Color.Transparent),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                        )
                    },
            ) {
                items(shown.size, key = { games[shown[it]].uri.toString() }) { pos ->
                    val i = shown[pos]
                    val g = games[i]
                    val on = i == sel
                    val lift by animateFloatAsState(if (on) 1.05f else 1f, tween(200), label = "showcase-lift")
                    val edge by animateColorAsState(if (on) Blue else Hair, tween(200), label = "showcase-edge")
                    val coverShape = RoundedCornerShape(12.dp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .graphicsLayer { scaleX = lift; scaleY = lift; alpha = if (on) 1f else 0.82f }
                                .fillMaxWidth()
                                .aspectRatio(ratio)
                                .clip(coverShape)
                                .border(if (on) 2.dp else 1.dp, edge, coverShape)
                                .combinedClickable(
                                    onClick = { if (on) onOpen(g) else onSelect(i) },
                                    onLongClick = { onDetails(g) },
                                ),
                        ) {
                            GameCoverArt(g, Modifier.fillMaxSize())
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            g.title, fontSize = 11.sp, color = if (on) Ink else Ink2,
                            fontWeight = if (on) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun filterLabel(f: ShowcaseFilter): String = when (f) {
    is ShowcaseFilter.Year -> f.year.toString()
    is ShowcaseFilter.Genre -> str(f.family.labelKey)
    is ShowcaseFilter.Region -> regionName(f.region)
}

/** The selected game's colour, from its cover (GameAccent), for the screen's gradient; null meanwhile. */
@Composable
internal fun rememberCoverColour(game: GameInfo?): Color? {
    val context = LocalContext.current
    val c by androidx.compose.runtime.produceState(
        com.armsx2.ui.nexus.GameAccent.cached(game)?.let { Color(it) }, game?.uri,
    ) {
        value = game?.let { com.armsx2.ui.nexus.GameAccent.load(context.applicationContext, it) }?.let { Color(it) }
    }
    return c
}

/**
 * The presentation (owner's design, 11/12): the game's art, edge to edge with no frame, fading into
 * the screen from about its middle down; the art's own colour (rememberCoverColour) tints it from the
 * bottom and from the left, where the text is. Of the art the app has, the cover's illustration is the
 * real one, so it is shown big, cropped to its middle and a little enlarged so the "PlayStation 2" band
 * and the corner marks fall outside; the title screen (GameArt) only stands in for a game with no cover.
 * Over it, at the bottom: the title, the tags, the synopsis and the studio. A tap opens the game.
 */
@Composable
private fun ShowcaseHero(
    game: GameInfo,
    wide: Boolean,
    filter: ShowcaseFilter?,
    onTag: (ShowcaseFilter) -> Unit,
    onOpen: (GameInfo) -> Unit,
) {
    val context = LocalContext.current
    val urls = remember(game.uri) { com.armsx2.ui.nexus.GameArt.urlsFor(context, game) }
    var tryIndex by remember(game.uri) { androidx.compose.runtime.mutableIntStateOf(0) }
    val cover = remember(game.uri, com.armsx2.CustomCovers.version.value) {
        runCatching { com.armsx2.CustomCovers.fileFor(context, game) }.getOrNull() ?: game.flatCoverUrl ?: game.coverUrl
    }
    val about by androidx.compose.runtime.produceState<com.armsx2.ui.nexus.GameAbout.About?>(null, game.serial) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.armsx2.ui.nexus.GameAbout.of(context, game.serial) }
    }
    val tone = (rememberCoverColour(game) ?: Color(0xFF285096)).let { androidx.compose.ui.graphics.lerp(it, Color.Black, 0.38f) }
    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null,
        ) { onOpen(game) },
    ) {
        // The header band's height (status bar + one row): the art starts under it (owner's choice C).
        val headerH = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 60.dp
        // The art and its tint, faded out towards the bottom as one layer.
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(0f to Color.Black, 0.45f to Color.Black, 1f to Color.Transparent),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                },
        ) {
            // The game's scene (libretro Named_Snaps, owner's choice), slowly zooming in and drifting
            // (Ken Burns, ~12 s each way) while the game is selected; the cover only when the game has
            // no scene, then its title screen.
            val snaps = remember(game.uri) { com.armsx2.ui.nexus.GameArt.snapsFor(context, game) }
            var snapIndex by remember(game.uri) { androidx.compose.runtime.mutableIntStateOf(0) }
            val snapUrl = snaps.getOrNull(snapIndex)
            var coverFailed by remember(cover) { androidx.compose.runtime.mutableStateOf(cover == null) }
            val drift = androidx.compose.animation.core.rememberInfiniteTransition(label = "showcase-kb")
            val kb by drift.animateFloat(
                0f, 1f,
                androidx.compose.animation.core.infiniteRepeatable(
                    tween(12000, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    androidx.compose.animation.core.RepeatMode.Reverse,
                ),
                label = "showcase-kb-t",
            )
            val kbModifier = Modifier.fillMaxSize().graphicsLayer {
                val z = 1.08f + kb * 0.14f
                scaleX = z; scaleY = z
                translationX = -size.width * 0.03f * kb
                translationY = -size.height * 0.02f * kb
            }
            if (snapUrl != null) {
                coil.compose.AsyncImage(
                    model = snapUrl, contentDescription = null, contentScale = ContentScale.Crop,
                    alignment = androidx.compose.ui.BiasAlignment(0f, -0.2f),
                    onError = { snapIndex++ },
                    modifier = kbModifier,
                )
            } else if (!coverFailed) {
                coil.compose.AsyncImage(
                    model = cover, contentDescription = null, contentScale = ContentScale.Crop,
                    alignment = androidx.compose.ui.BiasAlignment(0f, 0.15f),
                    onError = { coverFailed = true },
                    modifier = kbModifier,
                )
            } else {
                urls.getOrNull(tryIndex)?.let { url ->
                    coil.compose.AsyncImage(
                        model = url, contentDescription = null, contentScale = ContentScale.Crop,
                        onError = { if (tryIndex < urls.lastIndex) tryIndex++ },
                        modifier = kbModifier,
                    )
                }
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = 0.78f }.background(
                    Brush.verticalGradient(0f to Night.copy(alpha = 0.25f), 0.22f to Color.Transparent, 0.92f to tone),
                ),
            )
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = 0.78f }.background(
                    Brush.horizontalGradient(0f to tone, if (wide) 0.6f to Color.Transparent else 0.45f to Color.Transparent),
                ),
            )
            // Frosted glass over the art for the header (owner's request): the same picture, blurred,
            // shown only in the header's band, under a light glass tint — it moves with the art.
            val headerPx = with(androidx.compose.ui.platform.LocalDensity.current) { headerH.toPx() }
            val glassModel: Any? = snapUrl ?: cover?.takeIf { !coverFailed } ?: urls.getOrNull(tryIndex)
            if (glassModel != null) Box(
                Modifier.fillMaxSize()
                    // No edge (owner's request): the blur fades out down the header into the sharp art.
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(0f to Color.Black, (headerPx * 0.55f) / size.height to Color.Black,
                                (headerPx * 1.35f) / size.height to Color.Transparent),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                        )
                    }
                    .blur(22.dp),
            ) {
                coil.compose.AsyncImage(model = glassModel, contentDescription = null, contentScale = ContentScale.Crop,
                    alignment = androidx.compose.ui.BiasAlignment(0f, -0.2f), modifier = kbModifier)
            }
        }
        // A soft glass tint that melts into the art — no line, no shadow, no edge to the phone's top.
        Box(
            Modifier.fillMaxWidth().height(headerH * 1.4f).background(
                Brush.verticalGradient(0f to Night.copy(alpha = 0.40f), 0.45f to Night.copy(alpha = 0.18f), 1f to Color.Transparent),
            ),
        )
        Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth()
                .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.statusBars)
                .padding(start = 16.dp, end = 12.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black).padding(4.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.boot3d_n_land), contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                androidx.compose.ui.text.buildAnnotatedString {
                    withStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFFE8ECF7))) { append("NEXUS") }
                    withStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFF7FB3FF), fontWeight = FontWeight.Medium)) { append("2") }
                },
                fontSize = 18.sp, fontWeight = FontWeight.Light, letterSpacing = 6.sp, maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Text(str("games.section.library"), fontSize = 12.sp, color = Ink2, letterSpacing = 1.sp, maxLines = 1)
        }
        // The text, over the lower part of the art (shadowed so it reads on any picture).
        val shadow = androidx.compose.ui.graphics.Shadow(Night.copy(alpha = 0.75f), Offset(0f, 1f), 10f)
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .padding(start = 20.dp, end = if (wide) 28.dp else 30.dp, bottom = 2.dp),
        ) {
            Text(str("nexus.showcase.featured").uppercase(), fontSize = 9.sp, letterSpacing = 3.sp, color = Ink2,
                style = androidx.compose.ui.text.TextStyle(shadow = shadow))
            Text(
                game.title,
                style = androidx.compose.ui.text.TextStyle(shadow = shadow),
                fontSize = if (wide) 26.sp else 28.sp, lineHeight = if (wide) 30.sp else 32.sp,
                fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text("PlayStation 2", fontSize = 12.sp, color = Color(0xFFC9D6EE), style = androidx.compose.ui.text.TextStyle(shadow = shadow))
            ShowcaseTags(game, filter, onTag, Modifier.padding(top = 8.dp))
            val a = about
            if (a?.synopsis != null) {
                Spacer(Modifier.height(10.dp))
                Text(a.synopsis, style = androidx.compose.ui.text.TextStyle(shadow = shadow),
                    fontSize = 12.sp, lineHeight = 17.sp, color = Color(0xFFD5E2F7), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (a?.credits != null) {
                Spacer(Modifier.height(6.dp))
                Text(a.credits, style = androidx.compose.ui.text.TextStyle(shadow = shadow),
                    fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Blue, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * YEAR · GENRE · REGION as three small glass tags (owner's design): an icon and the value; a missing
 * one is left out. A tap filters the collection by it (lit while on); a second tap clears it.
 */
@Composable
private fun ShowcaseTags(game: GameInfo, filter: ShowcaseFilter?, onTag: (ShowcaseFilter) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val year = remember(game.serial) { com.armsx2.ui.nexus.GameGenre.yearOf(context, game.serial) }
    val genre = remember(game.serial) { com.armsx2.ui.nexus.GameGenre.of(context, game.serial) }
    val tags = buildList {
        year?.let { add(Triple("◷", it.toString(), ShowcaseFilter.Year(it) as ShowcaseFilter)) }
        genre?.let { add(Triple("◆", str(it.labelKey), ShowcaseFilter.Genre(it) as ShowcaseFilter)) }
        game.region?.let { add(Triple("◎", regionName(it), ShowcaseFilter.Region(it) as ShowcaseFilter)) }
    }
    if (tags.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tags.forEach { (icon, label, f) ->
            val on = filter == f
            val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            val pressed by press.collectIsPressedAsState()
            val up by animateFloatAsState(if (pressed || on) -2f else 0f, tween(160), label = "tag-up")
            val tagShape = CircleShape
            Row(
                Modifier
                    .graphicsLayer { translationY = up * density }
                    .clip(tagShape)
                    .background(
                        if (on) Brush.verticalGradient(listOf(Blue.copy(alpha = 0.34f), Blue.copy(alpha = 0.12f)))
                        else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.04f))),
                    )
                    .border(1.dp, Blue.copy(alpha = if (on) 0.7f else 0.24f), tagShape)
                    .clickable(press, null) { onTag(f) }
                    .padding(start = 9.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(icon, fontSize = 10.sp, color = Blue)
                Spacer(Modifier.width(6.dp))
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Ink, maxLines = 1)
            }
        }
    }
}

@Composable
private fun regionName(region: String): String {
    val key = "nexus.region." + region.replace(" ", "")
    val text = str(key)
    return if (text == key) region else text
}


/**
 * The library on a phone (owner's approved layout, 16/12, refined after the design review and chosen in the editor):
 * header with the order shown, the rail (Recentes, ★ Favoritos, Todos, the years, Sem ano) with a count under each
 * stop and the point of light under the chosen one, the covers in three columns in fine glass cases on a reflecting
 * floor, and the console panel with the disc, three fixed lines of facts and JOGAR. L1/R1 and A are hinted.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun YearGridLibrary(
    games: List<GameInfo>,
    sel: Int,
    years: List<Int>,
    hasNoYear: Boolean,
    yearFilter: Int?,
    poolCount: Int,
    stopCounts: Map<Int, Int>,
    sort: HomeSort,
    onYear: (Int?) -> Unit,
    onSelect: (Int) -> Unit,
    onOpen: (GameInfo) -> Unit,
    onPlay: (GameInfo) -> Unit,
    onDetails: (GameInfo) -> Unit,
    onSearch: () -> Unit,
    onSort: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stops = remember(years, hasNoYear) {
        listOf<Int?>(STOP_RECENT, STOP_FAVORITES, null) + years + (if (hasNoYear) listOf<Int?>(0) else emptyList())
    }
    val allLabel = str("nexus.library.allYears")
    val noYearLabel = str("nexus.library.noYear")
    val recentLabel = str("nexus.library.recent")
    val favLabel = str("nexus.library.favorites")
    fun label(y: Int?) = when (y) { null -> allLabel; 0 -> noYearLabel; STOP_RECENT -> recentLabel; STOP_FAVORITES -> favLabel; else -> y.toString() }
    val sortLabel = str(when (sort) { HomeSort.RecentlyPlayed -> "nexus.lib.sort.recent"; HomeSort.PlayTime -> "nexus.lib.sort.played"; else -> "nexus.lib.sort.title" })
    // Clear of the status bar and of the camera cutout (owner, 16/12: the Poco X7 Pro's notch sat on "Biblioteca";
    // with the status bar hidden its inset is zero, so the cutout inset is what counts).
    val topInset = maxOf(
        androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        androidx.compose.foundation.layout.WindowInsets.displayCutout.asPaddingValues().calculateTopPadding(),
    )
    Column(modifier.fillMaxSize().padding(top = topInset)) {
        // Header: the N, BIBLIOTECA, how many of the pool are shown and the order (tap to change), search and sort.
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF0B0F1C)), contentAlignment = Alignment.Center) {
                Text("N", fontSize = 19.sp, fontWeight = FontWeight.Black, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = Color(0xFF7F9CD8))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(str("games.section.library").uppercase(), fontSize = 17.sp, fontWeight = FontWeight.Light, letterSpacing = 5.sp, color = Ink, maxLines = 1,
                    fontFamily = com.armsx2.ui.theme.NexusInter)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        str("nexus.library.countOf").replace("{n}", games.size.toString()).replace("{total}", poolCount.toString()) +
                            (if (yearFilter == null) "" else if (yearFilter > 0) " · " + str("nexus.library.releasedIn").replace("{year}", yearFilter.toString()) else " · " + label(yearFilter)),
                        fontSize = 11.sp, letterSpacing = 0.4.sp, color = Ink2, maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusInter,
                    )
                    // The order, capitalised, with a drawn chevron (Inter has no "▾": it showed as a dot on the phone).
                    Row(
                        Modifier.clickable(onClickLabel = str("nexus.library.sort")) { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); onSort() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(" · " + sortLabel.replaceFirstChar { it.uppercase() }, fontSize = 11.sp, letterSpacing = 0.4.sp, color = Blue, maxLines = 1,
                            fontFamily = com.armsx2.ui.theme.NexusInter)
                        androidx.compose.foundation.Canvas(Modifier.padding(start = 3.dp).size(7.dp, 5.dp)) {
                            drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2f, size.height); close() }, Blue)
                        }
                    }
                }
            }
            RoundTool(str("games.search.placeholder"), onSearch) {
                androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_nx_search), null, tint = Ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            RoundTool(str("nexus.library.sort"), onSort) {
                androidx.compose.foundation.Canvas(Modifier.size(18.dp)) {
                    val u = size.width / 24f; val sw = 2f * u
                    fun l(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(Ink, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    l(7f, 4f, 7f, 20f); l(4f, 17f, 7f, 20f); l(10f, 17f, 7f, 20f)
                    l(17f, 20f, 17f, 4f); l(14f, 7f, 17f, 4f); l(20f, 7f, 17f, 4f)
                }
            }
        }
        // The light ruler (owner's choice, editor v102): no pad hints (owner, 16/12).
        YearRuler(years, hasNoYear, yearFilter, stopCounts, onYear, Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(top = 8.dp).height(62.dp))
        // The covers, on a reflecting floor.
        val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        LaunchedEffect(Unit) { HomeInputController.setColumnCount(3) }
        LaunchedEffect(sel, games) {
            val vis = gridState.layoutInfo.visibleItemsInfo
            val inView = vis.any { it.index == sel && it.offset.y >= 0 && it.offset.y + it.size.height <= gridState.layoutInfo.viewportEndOffset }
            if (!inView && sel in games.indices) runCatching { gridState.animateScrollToItem(sel) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                state = gridState,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 40.dp),
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(0f to Color.Transparent, 12.dp.toPx() / size.height to Color.Black, 0.86f to Color.Black, 1f to Color.Transparent),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                    },
            ) {
                items(games.size, key = { games[it].uri.toString() }) { i ->
                    val g = games[i]
                    LibraryCase(g, i == sel, onClick = { if (i == sel) onOpen(g) else onSelect(i) }, onLongClick = { onDetails(g) })
                }
            }
            // The floor (editor v105): the bases of the last whole row seen, mirrored right under it at 16%, fading
            // into the night; the case bottoms, not the tops of the covers.
            val floor by androidx.compose.runtime.remember(games) {
                androidx.compose.runtime.derivedStateOf {
                    val info = gridState.layoutInfo
                    val whole = info.visibleItemsInfo.filter { it.offset.y >= 0 && it.offset.y + it.size.height <= info.viewportEndOffset - 30 }
                    val lastY = whole.maxOfOrNull { it.offset.y }
                    if (lastY == null) null else {
                        val rowItems = whole.filter { it.offset.y == lastY }.sortedBy { it.index }
                        Triple(lastY + rowItems.first().size.height, rowItems.first().index, rowItems.size)
                    }
                }
            }
            floor?.let { (bottomPx, first, n) ->
                val gap = with(androidx.compose.ui.platform.LocalDensity.current) { 7.dp.roundToPx() }
                Row(
                    Modifier.align(Alignment.TopCenter).offset { androidx.compose.ui.unit.IntOffset(0, bottomPx + gap) }
                        .fillMaxWidth().height(28.dp).padding(horizontal = 22.dp)
                        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen; alpha = 0.16f }
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent)), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                        },
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    for (i in first until first + n) {
                        val g = games.getOrNull(i) ?: continue
                        Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).graphicsLayer { scaleY = -1f }) {
                            LibraryCover(g, Modifier.align(Alignment.BottomCenter).wrapContentHeight(Alignment.Bottom, unbounded = true).fillMaxWidth().aspectRatio(0.736f))
                        }
                    }
                    repeat(3 - n) { Spacer(Modifier.weight(1f)) }
                }
                Box(Modifier.align(Alignment.TopCenter).offset { androidx.compose.ui.unit.IntOffset(0, bottomPx + gap) }.fillMaxWidth().height(28.dp)
                    .background(Brush.verticalGradient(0f to Color.Transparent, 0.8f to Color(0xFF050B1C))))
            }
        }
        games.getOrNull(sel)?.let { ConsolePanel(it, onPlay, Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 10.dp)) }
    }
}

@Composable
private fun RoundTool(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF0C1730).copy(alpha = 0.5f))
            .border(1.dp, Blue.copy(alpha = 0.18f), CircleShape)
            .clickable(onClickLabel = label) { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); onClick() },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Reports the element's horizontal centre in its parent. */
private fun Modifier.onGloballyPositionedCompat(onCentre: (Float) -> Unit): Modifier =
    this.onGloballyPositioned { c -> onCentre(c.positionInParent().x + c.size.width / 2f) }

/** The cover art the library shows: the flat front scan (custom cover first), cropped to fill. */
@Composable
private fun LibraryCover(g: GameInfo, modifier: Modifier) {
    val context = LocalContext.current
    val flat = remember(g.uri, com.armsx2.CustomCovers.version.value) {
        runCatching { com.armsx2.CustomCovers.fileFor(context, g) }.getOrNull() ?: g.flatCoverUrl
    }
    var failed by remember(flat) { androidx.compose.runtime.mutableStateOf(flat == null) }
    if (failed) GameCoverArt(g, modifier, whole = true)
    else coil.compose.AsyncImage(model = flat, contentDescription = g.title, contentScale = ContentScale.Crop, onError = { failed = true }, modifier = modifier)
}

/** A soft blurred shadow drawn with the platform paint (real blur, as the editor's box-shadow). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.softShadow(
    left: Float, top: Float, right: Float, bottom: Float, radius: Float, blur: Float, color: Color,
) {
    if (color.alpha <= 0f) return
    drawIntoCanvas { c ->
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = android.graphics.Color.TRANSPARENT
            setShadowLayer(blur.coerceAtLeast(0.5f), 0f, 0f, color.toArgb())
        }
        c.nativeCanvas.drawRoundRect(left, top, right, bottom, radius, radius, p)
    }
}

/** One game standing on the shelf (owner's choice, editor v105): a thin case edge on the right and bottom, a two-layer
 *  contact shadow, the light from the top-left on the plastic. The chosen one grows 3% from its base (it never leaves
 *  the row) with a thin blue edge and a soft glow. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryCase(g: GameInfo, on: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val k by animateFloatAsState(if (on) 1f else 0f, tween(250), label = "case-on")
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier.fillMaxWidth().aspectRatio(0.736f)
            .graphicsLayer { val sc = 1f + 0.03f * k; scaleX = sc; scaleY = sc; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) }
            .drawBehind {
                val d = 1.dp.toPx(); val w = size.width; val h = size.height; val r = 6f * d
                // Contact shadow on the shelf.
                softShadow(w * 0.10f, h - 4f * d, w * 0.94f, h + 6f * d, 5f * d, 4f * d, Color.Black.copy(alpha = 0.7f))
                // Case thickness: right and bottom edge, dark to a little lighter, with a faint lit rim.
                drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF0A0D14), Color(0xFF1A1E27)), startX = 3f * d, endX = w + 3f * d),
                    Offset(3f * d, 3f * d), size, androidx.compose.ui.geometry.CornerRadius(r))
                drawRoundRect(Color.White.copy(alpha = 0.06f), Offset(3f * d, 3f * d), size, androidx.compose.ui.geometry.CornerRadius(r),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(d))
                // The face's own shadows: a tight one and a wide soft one below.
                softShadow(0f, 2f * d, w, h + 2f * d, r, 3f * d, Color.Black.copy(alpha = 0.6f))
                softShadow(8f * d, 14f * d, w - 8f * d, h + 6f * d, r, 22f * d, Color.Black.copy(alpha = 0.55f))
                if (k > 0f) softShadow(0f, 0f, w, h, r, 14f * d, Color(0xFF7FB3FF).copy(alpha = 0.30f * k))
            },
    ) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = 0.88f + 0.12f * k }
                .clip(shape)
                .background(Color(0xFF0A0F1C))
                .drawWithContent {
                    drawContent()
                    val px = 1.dp.toPx(); val r = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
                    drawRoundRect(Blue.copy(alpha = 0.18f), Offset(px / 2f, px / 2f), androidx.compose.ui.geometry.Size(size.width - px, size.height - px), r,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(px))
                }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(3.dp)
                .clip(RoundedCornerShape(3.dp)),
        ) {
            LibraryCover(g, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.linearGradient(0f to Color.White.copy(alpha = 0.10f), 0.30f to Color.Transparent, start = Offset.Zero, end = Offset(size.width, size.width)))
                drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.06f), 0.14f to Color.Transparent, 0.80f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.25f)))
            })
        }
        // The chosen edge: a 1.5 dp blue ring outside the face.
        if (k > 0f) Box(Modifier.matchParentSize().drawBehind {
            val px = 1.5f.dp.toPx()
            drawRoundRect(Blue.copy(alpha = 0.75f * k), Offset(-px / 2f, -px / 2f), androidx.compose.ui.geometry.Size(size.width + px, size.height + px),
                androidx.compose.ui.geometry.CornerRadius(6.dp.toPx() + px / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(px))
        })
    }
}

/** The region as a fixed three-letter code for the panel badge (editor v105). */
private fun regionCode(region: String): String = when (region.replace(" ", "")) {
    "USA" -> "EUA"; "Europe" -> "EUR"; "Japan" -> "JPN"; "Korea" -> "KOR"; "India" -> "IND"
    "China" -> "CHN"; "HongKong" -> "HKG"; "Asia" -> "ASI"; else -> region.take(3).uppercase()
}

/** Time played for the panel: "19 min", "2 h 5 min", "3 h". */
private fun panelTime(seconds: Long): String {
    val h = seconds / 3600L; val m = (seconds % 3600L) / 60L
    return when {
        h > 0L && m > 0L -> "$h h $m min"
        h > 0L -> "$h h"
        else -> "${m.coerceAtLeast(1L)} min"
    }
}

/** The console panel: the chosen game's disc in its tray; three fixed lines (name, facts with the region as a
 *  small badge, time played); JOGAR with the A hint. */
@Composable
private fun ConsolePanel(game: GameInfo, onPlay: (GameInfo) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    val year = remember(game.serial) { com.armsx2.ui.nexus.GameGenre.yearOf(context, game.serial) }
    val fam = remember(game.serial) { com.armsx2.ui.nexus.GameGenre.of(context, game.serial) }
    com.armsx2.PlayTime.revision.value
    val played = com.armsx2.PlayTime.playedSeconds(game.serial)
    val spinT = androidx.compose.animation.core.rememberInfiniteTransition(label = "panel-disc")
    val spin = spinT.animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(tween(9000, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
    // A short crossfade when the game changes (editor v105, 180 ms).
    val fade = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(game.uri) { fade.snapTo(0f); fade.animateTo(1f, tween(180, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    Row(
        modifier.fillMaxWidth().heightIn(min = 116.dp)
            .shadow(16.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF121D38), Color(0xFF0A1328), Color(0xFF08101F))))
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(Color(0xFF8CAADC).copy(alpha = 0.10f), Color.Transparent), center = Offset(size.width * 0.3f, 0f), radius = size.width * 0.7f))
                drawLine(Color(0xFFAAC8FF).copy(alpha = 0.16f), Offset(20.dp.toPx(), 0.5f), Offset(size.width - 20.dp.toPx(), 0.5f), 1.dp.toPx())
                drawRect(Color.Black.copy(alpha = 0.55f), Offset(0f, size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
            }
            .border(1.dp, Color(0xFF050A16), shape)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(84.dp).drawBehind {
                val r = size.minDimension / 2f
                drawCircle(Brush.radialGradient(0f to Color(0xFF0B1428), 0.86f to Color(0xFF0A1326), 0.95f to Color(0xFF060C1A), 1f to Color(0xFF03060D), radius = r), r)
                drawCircle(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), endY = size.height * 0.22f), r)
                val wi = 1.5f.dp.toPx()
                drawArc(Color(0xFF8CB4F0).copy(alpha = 0.24f), -20f, 130f, false, topLeft = Offset(wi, wi),
                    size = androidx.compose.ui.geometry.Size(size.width - 2f * wi, size.height - 2f * wi), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
            },
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.graphicsLayer { alpha = fade.value }) { com.armsx2.ui.nexus.NexusDisc(game, 76.dp, { spin.value }, trayStyle = true) } }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).graphicsLayer { alpha = fade.value }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(game.title.uppercase(), fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.Medium, color = Color(0xFFD9E4F5),
                fontFamily = com.armsx2.ui.theme.NexusSaira, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // Facts without "Sem ano" (editor v105): only what is known.
            if (year != null || fam != null || game.region != null) Row(verticalAlignment = Alignment.CenterVertically) {
                if (fam != null) { Box(Modifier.size(7.dp).clip(CircleShape).background(fam.color)); Spacer(Modifier.width(6.dp)) }
                if (year != null) Text(year.toString(), fontSize = 11.sp, color = Ink2, maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusInter)
                if (fam != null) {
                    if (year != null) Text(" · ", fontSize = 11.sp, color = Ink2, maxLines = 1)
                    Text(str(fam.labelKey), fontSize = 11.sp, color = fam.color.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontFamily = com.armsx2.ui.theme.NexusInter, modifier = Modifier.weight(1f, fill = false))
                }
                game.region?.let { rg ->
                    Spacer(Modifier.width(6.dp))
                    // Fixed three-letter code so the genre is never cut (editor v105).
                    Box(Modifier.heightIn(min = 16.dp).border(1.dp, Blue.copy(alpha = 0.3f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
                        Text(regionCode(rg), fontSize = 9.sp, letterSpacing = 0.7.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFA9BBDA), maxLines = 1,
                            fontFamily = com.armsx2.ui.theme.NexusInter)
                    }
                }
            }
            // Time with a small clock (editor v105): "19 min de jogo".
            Row(verticalAlignment = Alignment.CenterVertically) {
                val tint = Color(0xFF8CC0FF).copy(alpha = 0.7f)
                androidx.compose.foundation.Canvas(Modifier.size(10.dp)) {
                    val u = size.width / 24f; val st = androidx.compose.ui.graphics.drawscope.Stroke(2.4f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    drawCircle(tint, 9f * u, center, style = st)
                    drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(12f * u, 7f * u); lineTo(12f * u, 12f * u); lineTo(15f * u, 14f * u) }, tint, style = st)
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    if (played > 0) str("nexus.library.playedFor").replace("{time}", panelTime(played)) else com.armsx2.i18n.I18n.get("nexus.home.notPlayed"),
                    fontSize = 11.sp, color = tint, maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusInter,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        // Jogar: the Home's graphite key (owner, 16/12: "igual da tela Início (cor)") in its recess; sinks when pressed.
        val pill = RoundedCornerShape(10.dp)
        val keySrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val down by keySrc.collectIsPressedAsState()
        val press by animateFloatAsState(if (down) 1f else 0f, tween(80), label = "lib-key")
        Row(
            Modifier.height(52.dp)
                .drawBehind {
                    drawRoundRect(Color(0xFF04080F), cornerRadius = androidx.compose.ui.geometry.CornerRadius(13.dp.toPx()))
                    drawRoundRect(Color(0xFFAAC8FF).copy(alpha = 0.14f), Offset(2f, 2f), androidx.compose.ui.geometry.Size(size.width - 4f, size.height - 4f),
                        androidx.compose.ui.geometry.CornerRadius(12.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
                }
                .padding(4.dp)
                .graphicsLayer { val sc = 1f - 0.03f * press; scaleX = sc; scaleY = sc }
                .shadow((3f * (1f - press)).dp, pill, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(pill)
                .background(Brush.verticalGradient(listOf(Color(0xFF2A3756), Color(0xFF1A2440), Color(0xFF141C34))))
                .border(1.dp, Brush.verticalGradient(listOf(Color(0xFFC8DCFF).copy(alpha = 0.22f), Color.Transparent)), pill)
                .drawWithContent { drawContent(); if (press > 0f) drawRect(Color.Black.copy(alpha = 0.12f * press)) }
                .clickable(interactionSource = keySrc, indication = null) { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); onPlay(game) }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_nx_play), null, tint = Color(0xFFCFE0FF), modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(7.dp))
            Text(str("nexus.home.playNow"), fontSize = 15.sp, letterSpacing = 0.15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCFE0FF), maxLines = 1,
                fontFamily = com.armsx2.ui.theme.NexusInter)
        }
    }
}

/** Clock and star, drawn (no icon font): Recentes and Favoritos on the ruler. */
@Composable
private fun RulerIcon(fav: Boolean, tint: Color) {
    androidx.compose.foundation.Canvas(Modifier.size(12.dp)) {
        val u = size.width / 24f
        if (fav) {
            drawPath(androidx.compose.ui.graphics.Path().apply {
                moveTo(12f * u, 3f * u); lineTo(14.7f * u, 8.6f * u); lineTo(20.8f * u, 9.5f * u); lineTo(16.4f * u, 13.8f * u); lineTo(17.4f * u, 19.9f * u)
                lineTo(12f * u, 17f * u); lineTo(6.6f * u, 19.9f * u); lineTo(7.6f * u, 13.8f * u); lineTo(3.2f * u, 9.5f * u); lineTo(9.3f * u, 8.6f * u); close()
            }, tint)
        } else {
            val st = androidx.compose.ui.graphics.drawscope.Stroke(2f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawCircle(tint, 9f * u, center, style = st)
            drawLine(tint, Offset(12f * u, 7f * u), Offset(12f * u, 12f * u), 2f * u, androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(tint, Offset(12f * u, 12f * u), Offset(15f * u, 14f * u), 2f * u, androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

/**
 * The light ruler (owner's choice, editor v102): Recentes, Favoritos and Todos as small shortcuts at the left; then
 * "ANO DE LANÇAMENTO" over the logo's optical line, every year from one before the first to one after the last
 * (years with no game are dimmed and can't be picked), the count under each ("2 jogos"), and the point of light on
 * the chosen year; "Sem ano" at the right. Many years scroll, the chosen one kept in view.
 */
@Composable
private fun YearRuler(years: List<Int>, hasNoYear: Boolean, chosen: Int?, counts: Map<Int, Int>, onYear: (Int?) -> Unit, modifier: Modifier) {
    val pick: (Int?) -> Unit = { y -> com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); onYear(y) }
    Row(modifier, verticalAlignment = Alignment.Top) {
        // Shortcuts.
        Row(Modifier.padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            for (k in listOf(STOP_RECENT, STOP_FAVORITES, null)) {
                val on = chosen == k
                val tint = if (on) Ink else Color(0xFF8A9BBD)
                Row(
                    Modifier.clickable(onClickLabel = str(when (k) { STOP_RECENT -> "nexus.library.recent"; STOP_FAVORITES -> "nexus.library.favorites"; else -> "nexus.library.allYears" })) { pick(k) }
                        .drawBehind { if (on) drawLine(Blue, Offset(0f, size.height), Offset(size.width, size.height), 1.5f.dp.toPx()) }
                        .padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (k) {
                        STOP_RECENT -> RulerIcon(false, tint)
                        STOP_FAVORITES -> RulerIcon(true, tint)
                        else -> Text(str("nexus.library.allYears"), fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = tint, maxLines = 1,
                            fontFamily = com.armsx2.ui.theme.NexusInter)
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        // The ruler.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val span = if (years.isEmpty()) emptyList() else ((years.first() - 1)..(years.last() + 1)).toList()
            val slot = 46.dp
            val inner = maxOf(maxWidth, slot * span.size)
            val scroll = androidx.compose.foundation.rememberScrollState()
            val density = androidx.compose.ui.platform.LocalDensity.current
            val slotPx = with(density) { (inner / maxOf(1, span.size)).toPx() }
            val at = span.indexOf(chosen)
            val target = if (at >= 0) slotPx * (at + 0.5f) else Float.NaN
            val lightX = remember { androidx.compose.animation.core.Animatable(Float.NaN) }
            LaunchedEffect(target) {
                if (target.isNaN()) return@LaunchedEffect
                if (lightX.value.isNaN()) lightX.snapTo(target) else lightX.animateTo(target, tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                val vp = with(density) { maxWidth.toPx() }
                runCatching { scroll.animateScrollTo((target - vp / 2f).toInt().coerceAtLeast(0)) }
            }
            Text(str("nexus.library.releaseYear").uppercase(), fontSize = 8.5.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold,
                color = Blue.copy(alpha = 0.75f), maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusInter)
            Box(
                Modifier.horizontalScroll(scroll).width(inner).fillMaxHeight()
                    .drawBehind {
                        val y = 34.dp.toPx(); val h = 1.4f.dp.toPx()
                        drawRect(Brush.horizontalGradient(0f to Color(0xFF2878FF).copy(alpha = 0f), 0.15f to Color(0xFF3C8CFF).copy(alpha = 0.6f), 0.85f to Color(0xFF3C8CFF).copy(alpha = 0.6f), 1f to Color(0xFF2878FF).copy(alpha = 0f)),
                            Offset(0f, y - h / 2f), androidx.compose.ui.geometry.Size(size.width, h))
                        val x = lightX.value
                        if (!x.isNaN() && chosen != null && chosen > 0) {
                            val c = Offset(x, y)
                            val r = 45.dp.toPx()
                            withTransform({ scale(1f, 1f / 3f, pivot = c) }) {
                                drawCircle(Brush.radialGradient(listOf(Color(0xFF3C8CFF).copy(alpha = 0.5f), Color.Transparent), center = c, radius = r), r, c)
                            }
                            val sp = 17.dp.toPx()
                            withTransform({ scale(1f, 2f / 17f, pivot = c) }) {
                                drawCircle(Brush.radialGradient(0f to Color.White, 0.4f to Color(0xFFBFE0FF), 1f to Color.Transparent, center = c, radius = sp), sp, c)
                            }
                        }
                    },
            ) {
                Row(Modifier.fillMaxSize()) {
                    for (y in span) {
                        val has = y in years
                        val on = y == chosen
                        val n = counts[y] ?: 0
                        Column(
                            Modifier.weight(1f).fillMaxHeight().then(if (has) Modifier.clickable(onClickLabel = y.toString()) { pick(y) } else Modifier).padding(top = 13.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(y.toString(), fontSize = if (on) 13.sp else 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (on) Ink else if (has) Ink2 else Color(0xFF3E4C68), maxLines = 1, softWrap = false, fontFamily = com.armsx2.ui.theme.NexusInter)
                            Spacer(Modifier.height(if (on) 6.dp else 8.dp))
                            if (has) Text(
                                str(if (n == 1) "nexus.library.gameOne" else "nexus.library.gameMany").replace("{n}", n.toString()),
                                fontSize = 9.sp, fontWeight = FontWeight.Medium, color = Color(0xFF7FB3FF).copy(alpha = 0.65f), maxLines = 1, softWrap = false,
                                fontFamily = com.armsx2.ui.theme.NexusInter,
                            )
                        }
                    }
                }
            }
        }
        if (hasNoYear) {
            Spacer(Modifier.width(10.dp))
            val on = chosen == 0
            Row(Modifier.padding(top = 22.dp).clickable(onClickLabel = str("nexus.library.noYear")) { pick(0) }, verticalAlignment = Alignment.CenterVertically) {
                Text(str("nexus.library.noYear"), fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) Ink else Color(0xFF7686A6), maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusInter)
                Text(" " + (counts[0] ?: 0), fontSize = 9.sp, color = Color(0xFF7FB3FF).copy(alpha = 0.6f), maxLines = 1)
            }
        }
    }
}
