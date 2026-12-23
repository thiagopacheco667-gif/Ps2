package com.armsx2.ui.home

import androidx.compose.animation.AnimatedContent
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
    removedCount: Int = 0,
    onRemoved: () -> Unit = {},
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
            DesignText { YearGridLibrary(games, sel, years, hasNoYear, yearFilter, poolCount, stopCounts, sort, onYear, onSelect, onOpen, onPlay, onDetails, onSearch, onSort, removedCount = removedCount, onRemoved = onRemoved) }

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
    removedCount: Int = 0,
    onRemoved: () -> Unit = {},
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
        // Header (owner, 17/12, hd + sb): the three-case emblem and BIBLIOTECA in a thin lettering lit from above, a
        // point of light crossing under it once on each entry; under it only the count. Search and sort are round
        // graphite keys; the order shows in a short note when it changes.
        // The light wave over BIBLIOTECA (owner, 19/12): on each entry the brightness runs over the letters with the point of
        // light under them (same time, same curve, same rise and fall); then a slower wave passes over the letters every
        // 5.2 s, from 4.15 s on, like the Home's "Pronto para jogar?". With the phone's reduced animations, neither.
        val reduced = rememberReducedMotion()
        val entry = remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
        val wave = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(reduced) {
            if (reduced) { entry.snapTo(1f); return@LaunchedEffect }
            entry.snapTo(0f)
            delay(350)
            entry.animateTo(1f, tween(3200, easing = androidx.compose.animation.core.LinearEasing))
            delay(600)
            while (true) { wave.snapTo(0f); wave.animateTo(1f, tween(5200, easing = androidx.compose.animation.core.LinearEasing)) }
        }
        var sortNote by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
        var lastSort by remember { androidx.compose.runtime.mutableStateOf(sort) }
        val sortText = str(when (sort) { HomeSort.RecentlyPlayed -> "nexus.library.sortNote.recent"; HomeSort.PlayTime -> "nexus.library.sortNote.played"; else -> "nexus.library.sortNote.title" })
        LaunchedEffect(sort) {
            if (sort == lastSort) return@LaunchedEffect
            lastSort = sort
            sortNote = sortText
            delay(1800)
            sortNote = null
        }
        Box(Modifier.fillMaxWidth()) {
            // Fitted to the phone's width (owner's video, 17/12: on a phone narrower than the editor's the word ran
            // under the search key and the count was cut).
            val fit = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / 443f).coerceIn(0.72f, 1f)
            Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 6.dp).heightIn(min = 57.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LibraryEmblem(Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Box(contentAlignment = Alignment.BottomCenter) {
                            // Printed on the console, so in Saira (owner, 19/12, item 2), capitals kept (item 1).
                            // The editor's line is 1 (24 px), the letters centred in it like CSS's half-leading (cssLine).
                            Text(str("games.section.library").uppercase(), fontSize = (24 * fit).sp, letterSpacing = (24 * 0.32f * fit).sp, fontWeight = FontWeight.ExtraLight,
                                maxLines = 1, softWrap = false,
                                modifier = Modifier.padding(bottom = 4.dp).cssLine(24.dp * fit)
                                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                                    .drawWithContent { drawContent(); if (!reduced) drawTitleWave(entry.value, wave.value) },
                                style = androidx.compose.material3.LocalTextStyle.current.merge(androidx.compose.ui.text.TextStyle(fontFamily = com.armsx2.ui.theme.NexusSaira,
                                    brush = Brush.verticalGradient(listOf(Color(0xFFEAF2FF), Color(0xFF8CC0FF))))))
                            // The light under the word: once per entry, nothing left after it (no reflection, lt).
                            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.matchParentSize()) {
                                OpticalSweep({ entry.value }, maxWidth, Modifier.align(Alignment.BottomCenter).offset(y = 5.dp))
                            }
                        }
                    }
                    val total = poolCount
                    // As the approved editor shows it (19/12, items 1 and 6): written normally, .01em, 11 sp.
                    Text(
                        if (games.size == total) str(if (total == 1) "nexus.library.gameOne" else "nexus.library.gameMany").replace("{n}", total.toString())
                        else str("nexus.library.nOfTotal").replace("{n}", games.size.toString()).replace("{total}", total.toString()),
                        fontSize = 11.sp, letterSpacing = 0.11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8CC0FF), maxLines = 1,
                        fontFamily = com.armsx2.ui.theme.NexusPlexCondensed,
                        // Where the editor puts it (its 9 + 3 px under the word, measured on the picture: 14 dp here).
                        modifier = Modifier.padding(start = 32.dp, top = 14.dp),
                    )
                }
                RoundGraphiteKey(40.dp, str("games.search.placeholder"), onSearch, touch = 48.dp) {
                    androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_nx_search), null, tint = GraphiteInk, modifier = Modifier.size(17.dp))
                }
                RoundGraphiteKey(40.dp, str("nexus.library.sort"), onSort, touch = 48.dp, sound = com.armsx2.NexusSons::ordem) {
                    androidx.compose.foundation.Canvas(Modifier.size(17.dp)) {
                        val u = size.width / 24f; val sw = 2f * u
                        fun l(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(GraphiteInk, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        l(7f, 4f, 7f, 20f); l(4f, 17f, 7f, 20f); l(10f, 17f, 7f, 20f)
                        l(17f, 20f, 17f, 4f); l(14f, 7f, 17f, 4f); l(20f, 7f, 17f, 4f)
                    }
                }
            }
            // The order's note, briefly (1.8 s), under the sort key.
            androidx.compose.animation.AnimatedVisibility(
                visible = sortNote != null,
                enter = fadeIn(tween(200)) + androidx.compose.animation.slideInVertically(tween(200)) { -it / 6 },
                exit = fadeOut(tween(300)),
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 58.dp, end = 20.dp),
            ) {
                Box(
                    Modifier.height(26.dp)
                        .drawBehind { softShadow(0f, 6.dp.toPx(), size.width, size.height + 6.dp.toPx(), 13.dp.toPx(), 14.dp.toPx(), Color(0xFF00020A).copy(alpha = 0.5f)) }
                        .clip(RoundedCornerShape(13.dp)).background(Color(0xFF0A1430).copy(alpha = 0.88f))
                        .border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.35f), RoundedCornerShape(13.dp))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(sortNote ?: "", fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = Ink, maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusPlexCondensed) }
            }
        }
        // The years in a glass display tray, reflected on the floor (owner, 17/12, tl): only the years the games have.
        VitrineRail(years, yearFilter, stopCounts, onYear, Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 7.dp).height(60.dp))
        // The covers (no floor reflection, owner 17/12).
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
                // The editor's grid starts 6 dp above the rail's bottom with 24 dp of padding: the cases 18 dp under the rail.
                contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 18.dp, bottom = 28.dp),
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
                    LibraryCase(g, i == sel, onClick = { com.armsx2.NexusSons.estojo(); if (i == sel) onOpen(g) else onSelect(i) }, onLongClick = { onDetails(g) })
                }
                // Nexus2 (owner, 23/12): the way back for a removed game, after the last one.
                if (removedCount > 0 && yearFilter == null) item(key = "removed", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    RemovedGamesKey(removedCount, onRemoved)
                }
            }
        }
        games.getOrNull(sel)?.let { ConsolePanel(it, onPlay, Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)) }
    }
}

@Composable
private fun RoundTool(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF0A1430).copy(alpha = 0.5f))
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
internal fun LibraryCover(g: GameInfo, modifier: Modifier) {
    val context = LocalContext.current
    val flat = remember(g.uri, com.armsx2.CustomCovers.version.value) {
        runCatching { com.armsx2.CustomCovers.fileFor(context, g) }.getOrNull() ?: g.flatCoverUrl
    }
    var failed by remember(flat) { androidx.compose.runtime.mutableStateOf(flat == null) }
    if (failed) GameCoverArt(g, modifier, whole = true)
    else coil.compose.AsyncImage(model = flat, contentDescription = g.title, contentScale = ContentScale.Crop, onError = { failed = true }, modifier = modifier)
}

/** One game standing on the shelf (owner, 17/12: sh + cq1): the Home's glass case — a faint glass tint on the plastic,
 *  a lit top edge — a thin thickness lit from above (it shows at the bottom), a light contact shadow and a delicate
 *  drop shadow. The chosen one grows 3% from its base with a thin blue edge and a soft glow. */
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
                // Contact shadow on the shelf: light, soft.
                softShadow(w * 0.06f, h - 5f * d, w * 0.94f, h + 5f * d, 5f * d, 5f * d, Color(0xFF01030A).copy(alpha = 0.32f))
                // Thickness, lit from above: it shows mostly at the bottom.
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF151A24), Color(0xFF080A10)), startY = 3f * d, endY = h + 3f * d),
                    Offset(1f * d, 3f * d), size, androidx.compose.ui.geometry.CornerRadius(r))
                drawRect(Color(0xFF8A9BBD).copy(alpha = 0.06f), Offset(1f * d + r, h + 2f * d), androidx.compose.ui.geometry.Size(w - 2f * r, d))
                // The case's delicate drop shadow: 0 1px 2px .35 and 0 8px 14px -8px .30.
                softShadow(0f, 1f * d, w, h + 1f * d, r, 2f * d, Color.Black.copy(alpha = 0.35f))
                softShadow(8f * d, 16f * d, w - 8f * d, h, r, 14f * d, Color.Black.copy(alpha = 0.30f))
                if (k > 0f) softShadow(0f, 0f, w, h, r, 14f * d, Color(0xFF8CC0FF).copy(alpha = 0.30f * k))
            },
    ) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = 0.88f + 0.12f * k }
                .clip(shape)
                .background(Color(0xFF050B1C))
                .background(Brush.verticalGradient(0f to Color(0xFFC8DCFF).copy(alpha = 0.12f), 0.28f to Color(0xFFC8DCFF).copy(alpha = 0.03f), 1f to Color(0xFFC8DCFF).copy(alpha = 0.05f)))
                .drawWithContent {
                    drawContent()
                    val px = 1.dp.toPx()
                    drawRoundRect(Color(0xFFC8DCFF).copy(alpha = 0.10f), Offset(px / 2f, px / 2f), androidx.compose.ui.geometry.Size(size.width - px, size.height - px),
                        androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(px))
                    drawRect(Color(0xFFEAF2FF).copy(alpha = 0.26f), Offset(4.dp.toPx(), 0f), androidx.compose.ui.geometry.Size(size.width - 8.dp.toPx(), px))
                    drawRect(Color.Black.copy(alpha = 0.35f), Offset(4.dp.toPx(), size.height - px), androidx.compose.ui.geometry.Size(size.width - 8.dp.toPx(), px))
                }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(3.dp)
                .clip(RoundedCornerShape(3.dp)),
        ) {
            LibraryCover(g, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().drawBehind { drawCoverFilm() })
        }
        // The chosen edge: a 1.5 dp blue ring outside the face.
        if (k > 0f) Box(Modifier.matchParentSize().drawBehind {
            val px = 1.5f.dp.toPx()
            drawRoundRect(Blue.copy(alpha = 0.75f * k), Offset(-px / 2f, -px / 2f), androidx.compose.ui.geometry.Size(size.width + px, size.height + px),
                androidx.compose.ui.geometry.CornerRadius(6.dp.toPx() + px / 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(px))
            // The one visible focus for the controller (owner, 19/12, item 3): #8CC0FF, 2 dp, 3 dp away.
            if (on && com.armsx2.ui.common.PadInput.active.value) {
                val gap = 3.dp.toPx(); val w = 2.dp.toPx(); val o = gap + w / 2f
                drawRoundRect(Color(0xFF8CC0FF), Offset(-o, -o), androidx.compose.ui.geometry.Size(size.width + 2f * o, size.height + 2f * o),
                    androidx.compose.ui.geometry.CornerRadius(6.dp.toPx() + o), style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            }
        })
    }
}

/** A line of a fixed height [h] with the text centred in it, as CSS draws `line-height: h` (the half-leading may be
 *  negative: the letters keep their size and overflow the line evenly). The editor's text uses lines of 1 here. */
private fun Modifier.cssLine(h: androidx.compose.ui.unit.Dp): Modifier = this.layout { m, c ->
    val p = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
    val hh = h.roundToPx()
    layout(p.width, hh) { p.place(0, (hh - p.height) / 2) }
}

/** The region as a fixed three-letter code for the panel badge (editor v105). */
internal fun regionCode(region: String): String = when (region.replace(" ", "")) {
    "USA" -> "EUA"; "Europe" -> "EUR"; "Japan" -> "JPN"; "Korea" -> "KOR"; "India" -> "IND"
    "China" -> "CHN"; "HongKong" -> "HKG"; "Asia" -> "ASI"; else -> region.take(3).uppercase()
}

/** The console panel (owner, 17/12): the chosen game's disc in a tray lit from above; the name in the Home's
 *  lettering (always two lines' room, so nothing jumps), the facts (genre colour only on the dot), the time played in
 *  the same blue as on the Home; the Home's graphite Jogar key, same size and icon. */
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
    // A short crossfade when the game changes (editor v105, 180 ms); none with the phone's reduced animations.
    val reduced = rememberReducedMotion()
    val fade = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(game.uri) { if (reduced) return@LaunchedEffect; fade.snapTo(0f); fade.animateTo(1f, tween(180, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    // The Home's glass lid on this disc too (owner, 18/12, items 13 and 14): ajar while choosing, closed by Jogar (the game
    // opens once it has closed), open again when another game is chosen; a tap on it or on the disc closes and opens it.
    val lid = remember { CdLid() }
    CdLidMotion(lid, reduced)
    LaunchedEffect(game.uri) { lid.open = true }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Entering a game dives into the disc as on the Início (owner, 22/12): where the tray and the panel are, and the
    // disc's label read ahead once the choice has settled.
    val lugar = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(2) }
    LaunchedEffect(game.uri, reduced) {
        if (reduced) return@LaunchedEffect
        delay(500)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.armsx2.ui.nexus.cena.CenaArte.disco(context, game).prepara() }
    }
    fun joga() {
        val mergulho = com.armsx2.ui.nexus.cena.Mergulho
        if (mergulho.voo.value != null) return
        com.armsx2.NexusSons.entrar()
        val arte = com.armsx2.ui.nexus.cena.CenaArte.discoPronto(game)
        val tray = lugar[0]?.takeIf { it.isAttached }; val panel = lugar[1]?.takeIf { it.isAttached }
        if (reduced || arte == null || tray == null || panel == null) { scope.launch { lid.closeAndWait(); onPlay(game) }; return }
        com.armsx2.NexusAmbient.theme(true, 300)
        lid.open = false
        val t = tray.positionInRoot(); val p = panel.positionInRoot()
        mergulho.comeca(com.armsx2.ui.nexus.cena.Mergulho.Voo(
            // The lid is drawn at 95.744 % of the well (LidOverlay): the same tray for the dive.
            centro = Offset(t.x + tray.size.width / 2f, t.y + tray.size.height / 2f), u = tray.size.width * (1f - 2f * 0.02128f) / 99f,
            painel = androidx.compose.ui.geometry.Rect(p, androidx.compose.ui.geometry.Size(panel.size.width.toFloat(), panel.size.height.toFloat())),
            arte = arte, angulo = spin.value + 0.04f * com.armsx2.ui.nexus.cena.Mergulho.IMP, abre = { onPlay(game) },
        ))
    }
    // Fitted to the phone's width like the Home's panel (owner's video, 17/12: the genre had no room left).
    val fit = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / 443f).coerceIn(0.72f, 1f)
    Row(
        modifier.fillMaxWidth().heightIn(min = 116.dp)
            .onGloballyPositioned { lugar[1] = it }
            .graphicsLayer { translationY = com.armsx2.ui.nexus.cena.Mergulho.trancoPainel() }
            // 0 -6px 16px rgba(0,0,0,.55): the shadow rises over the covers; 1 px dark ring.
            .drawBehind {
                softShadow(0f, -6.dp.toPx(), size.width, size.height - 6.dp.toPx(), 20.dp.toPx(), 16.dp.toPx(), Color.Black.copy(alpha = 0.55f))
                drawRoundRect(Color(0xFF050B1C), Offset(-1.dp.toPx(), -1.dp.toPx()), androidx.compose.ui.geometry.Size(size.width + 2.dp.toPx(), size.height + 2.dp.toPx()),
                    androidx.compose.ui.geometry.CornerRadius(21.dp.toPx()))
            }
            .clip(shape)
            .background(Brush.verticalGradient(0f to Color(0xFF121E3E), 0.6f to Color(0xFF0A1430), 1f to Color(0xFF050B1C)))
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(Color(0xFF8A9BBD).copy(alpha = 0.10f), Color.Transparent), center = Offset(size.width * 0.3f, 0f), radius = size.width * 0.7f))
                drawRect(Color(0xFF8CC0FF).copy(alpha = 0.16f), Offset.Zero, androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
                drawRect(Color.Black.copy(alpha = 0.55f), Offset(0f, size.height - 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width, 2.dp.toPx()))
            }
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The tray, lit from above like the Home's (ps2), with a fixed highlight over the turning disc.
        Box(Modifier.size(88.dp * fit).onGloballyPositioned { lugar[0] = it }.drawBehind { drawTopLitWell() }, contentAlignment = Alignment.Center) {
            Box(Modifier.graphicsLayer { alpha = fade.value }) { com.armsx2.ui.nexus.NexusDisc(game, 80.dp * fit, { spin.value }, trayStyle = true) }
            Box(Modifier.matchParentSize().drawBehind { drawTopLitHighlight(4.dp.toPx()) })
            // Once latched, the dive draws the lid itself: this one leaves, so no edge of it shows around the disc.
            LidOverlay(88.dp * fit, lid, Modifier.graphicsLayer {
                val m = com.armsx2.ui.nexus.cena.Mergulho
                alpha = if (m.voo.value != null && m.ms.floatValue > com.armsx2.ui.nexus.cena.Mergulho.IMP) 0f else 1f
            })
        }
        Spacer(Modifier.width(12.dp * fit))
        Column(Modifier.weight(1f).graphicsLayer { alpha = fade.value }, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            // The name in the Home's lettering (rv7), two lines' room always (rv4).
            Box(Modifier.heightIn(min = 40.dp), contentAlignment = Alignment.BottomStart) {
                Text(game.title.uppercase(), fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = (16 * 0.06f).sp, color = Color(0xFFEAF2FF),
                    style = androidx.compose.ui.text.TextStyle(fontFamily = com.armsx2.ui.theme.NexusPlexCondensed, fontWeight = FontWeight.Medium,
                        shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, -1f), 0f)),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            // Facts without "Sem ano": the genre's colour only on the dot, the word in grey (co2).
            Row(Modifier.heightIn(min = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (fam != null) { Box(Modifier.size(7.dp).clip(CircleShape).background(fam.color)); Spacer(Modifier.width(6.dp)) }
                if (year != null) Text(year.toString(), fontSize = 11.sp, color = Ink2, maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusPlexCondensed)
                if (fam != null) {
                    // 6 dp on each side of the dot, as the editor's row of facts.
                    if (year != null) { Spacer(Modifier.width(6.dp)); Text("·", fontSize = 11.sp, color = Ink2, maxLines = 1, fontFamily = com.armsx2.ui.theme.NexusPlexCondensed); Spacer(Modifier.width(6.dp)) }
                    Text(str(fam.labelKey), fontSize = 11.sp, color = Ink2, maxLines = 1, softWrap = false,
                        fontFamily = com.armsx2.ui.theme.NexusPlexCondensed)
                }
                game.region?.let { rg ->
                    Spacer(Modifier.width(6.dp))
                    // The badge gives way first when there is no room (the genre stays whole).
                    Box(Modifier.weight(1f, fill = false).heightIn(min = 16.dp).border(1.dp, Blue.copy(alpha = 0.3f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
                        // Capitals at 12 sp at least (owner, 19/12, item 6).
                        Text(regionCode(rg), fontSize = 12.sp, lineHeight = 14.sp, letterSpacing = (12 * 0.08f).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFA9BBDA), maxLines = 1,
                            fontFamily = com.armsx2.ui.theme.NexusPlexCondensed)
                    }
                }
            }
            PlayTimeLine(played)
        }
        Spacer(Modifier.width(10.dp))
        // The approved press (owner, 17/12, item 7, "luz que apaga"), and the game opens only once the
        // lid has closed (about half a second, as on the Home).
        GraphiteKey(str("nexus.home.playNow"), showPlay = true, onClick = { joga() },
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 3.dp), k = fit,
            // The editor keeps this key in Inter (its pj4 rule outweighs the interface face here).
            focus = Modifier.homeFocusRing(12.dp * fit), lightPress = true)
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
/** The three-case emblem by the title (hd), with the sharper drawing chosen on 17/12 (item 4): a little more air between
 *  the cases, a fine edge on each, the side ones at .62, a lighter glow; in the 12 tones (19/12, item 9). */
@Composable
private fun LibraryEmblem(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawBehind {
        val r = size.maxDimension * 0.62f
        drawCircle(Brush.radialGradient(listOf(Color(0xFF3C8CFF).copy(alpha = 0.26f), Color.Transparent), radius = r), r)
    }) {
        val u = size.width / 24f
        val cr = androidx.compose.ui.geometry.CornerRadius(1f * u)
        val edge = androidx.compose.ui.graphics.drawscope.Stroke(0.55f * u)
        val tip = androidx.compose.ui.graphics.drawscope.Stroke(0.6f * u, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        fun side(x: Float, y: Float, h: Float) {
            drawRoundRect(Color(0xFF8CC0FF).copy(alpha = 0.62f), Offset(x * u, y * u), androidx.compose.ui.geometry.Size(4.5f * u, h * u), cr)
            drawRoundRect(Color(0xFFC8DCFF).copy(alpha = 0.55f), Offset(x * u, y * u), androidx.compose.ui.geometry.Size(4.5f * u, h * u), cr, style = edge)
            drawLine(Color(0xFFEAF2FF).copy(alpha = 0.75f), Offset((x + 1f) * u, (y + 0.75f) * u), Offset((x + 3.5f) * u, (y + 0.75f) * u), tip.width, tip.cap)
        }
        side(3.2f, 6f, 13f)
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFEAF2FF), Color(0xFF8CC0FF)), startY = 4f * u, endY = 19f * u), Offset(9.75f * u, 4f * u), androidx.compose.ui.geometry.Size(4.5f * u, 15f * u), cr)
        drawRoundRect(Color(0xFFEAF2FF).copy(alpha = 0.7f), Offset(9.75f * u, 4f * u), androidx.compose.ui.geometry.Size(4.5f * u, 15f * u), cr, style = edge)
        withTransform({ rotate(8f, Offset(18.55f * u, 19f * u)) }) { side(16.3f, 7f, 12f) }
        drawRoundRect(Color(0xFF3C8CFF), Offset(2f * u, 20.2f * u), androidx.compose.ui.geometry.Size(20f * u, 1.4f * u), androidx.compose.ui.geometry.CornerRadius(0.7f * u))
    }
}

/**
 * The light wave over BIBLIOTECA (owner, 19/12; the editor's .bwv1 and .bwv2): a white band (rgba(191,224,255,.6) at its
 * sides) a quarter of the word wide on each side of its centre, drawn over the letters only. On the entry ([entry] 0 → 1,
 * 3.2 s) it follows the point of light of [OpticalSweep] under the word, with the same curve and the same rise and fall;
 * afterwards [wave] runs a pass every 5.2 s: left to right in the first 55 %, then off the word until the next pass.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTitleWave(entry: Float, wave: Float) {
    fun ease(x: Float) = if (x < 0.5f) 2f * x * x else 1f - (-2f * x + 2f).let { it * it } / 2f
    fun lerp(k0: FloatArray, vv: FloatArray, t: Float): Float {
        if (t <= k0[0]) return vv[0]
        for (i in 1 until k0.size) if (t <= k0[i]) return vv[i - 1] + (vv[i] - vv[i - 1]) * (t - k0[i - 1]) / (k0[i] - k0[i - 1])
        return vv.last()
    }
    val w = size.width
    val cx: Float
    val a: Float
    if (entry < 1f) {
        cx = (0.04f + 0.86f * ease((entry / 0.74f).coerceAtMost(1f))) * w
        a = lerp(floatArrayOf(0f, 0.12f, 0.38f, 0.62f, 0.76f, 0.82f), floatArrayOf(0f, 0.4f, 1f, 0.45f, 0.08f, 0f), entry)
    } else {
        if (wave >= 0.55f) return
        cx = (-0.25f + 1.5f * ease(wave / 0.55f)) * w
        a = 1f
    }
    if (a <= 0.005f) return
    val half = 0.25f * w
    drawRect(
        Brush.horizontalGradient(
            0f to Color.Transparent, 0.3f to Color(0xFFBFE0FF).copy(alpha = 0.6f * a), 0.5f to Color.White.copy(alpha = a),
            0.7f to Color(0xFFBFE0FF).copy(alpha = 0.6f * a), 1f to Color.Transparent,
            startX = cx - half, endX = cx + half,
        ),
        blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop,
    )
}

/**
 * The years in a glass display tray, mirrored on the floor (owner, 17/12, "vitrine refletida"): Recentes, Favoritos and
 * Todos as round graphite buttons with a small LED under each; then one glass tray with a key per year the games have
 * (no "Sem ano"), each lit from below by how many games that year has; the chosen year becomes a glass lens with a
 * spark on the line of light under the tray. Keys are at least 46 dp; if they don't fit they scroll inside the tray.
 */
@Composable
private fun VitrineRail(years: List<Int>, chosen: Int?, counts: Map<Int, Int>, onYear: (Int?) -> Unit, modifier: Modifier) {
    val pick: (Int?) -> Unit = { y -> onYear(y) }
    // The keys' own 6 dp touch margin gives the left inset, so the first key starts 22 dp in, as in the editor (19/12).
    Row(modifier.padding(end = 6.dp), verticalAlignment = Alignment.Top) {
        for (k in listOf(STOP_RECENT, STOP_FAVORITES, null)) {
            val on = chosen == k
            val label = str(when (k) { STOP_RECENT -> "nexus.library.recent"; STOP_FAVORITES -> "nexus.library.favorites"; else -> "nexus.library.allYears" })
            val led by animateFloatAsState(if (on) 1f else 0f, tween(250), label = "rail-led")
            Box(Modifier.drawWithContent {
                drawContent()
                // The LED, 5 dp under the button.
                val c = Offset(size.width / 2f, size.height / 2f + 16.dp.toPx() + 7.dp.toPx())
                // A 4 dp dot with the editor's 6 px glow (0 0 6px rgba(140,192,255,.9)).
                if (led > 0f) drawCircle(Brush.radialGradient(listOf(Color(0xFF8CC0FF).copy(alpha = 0.7f * led), Color.Transparent), center = c, radius = 5.dp.toPx()), 5.dp.toPx(), c)
                drawCircle(androidx.compose.ui.graphics.lerp(Color(0xFF8CC0FF).copy(alpha = 0.16f), Color(0xFF8CC0FF), led), 2.dp.toPx(), c)
            }) {
                RoundGraphiteKey(32.dp, label, { pick(k) }, width = if (k == null) 52.dp else 32.dp, ringAlpha = 0.14f, selected = on, touch = 48.dp, touchWidth = 44.dp, sound = com.armsx2.NexusSons::anos) {
                    val tint = if (on) Ink else SecondaryGrey
                    when (k) {
                        STOP_RECENT -> RulerIcon(false, tint)
                        STOP_FAVORITES -> RulerIcon(true, tint)
                        else -> Text(label, fontSize = 11.sp, letterSpacing = 0.22.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = tint,
                            maxLines = 1, softWrap = false, fontFamily = com.armsx2.ui.theme.NexusPlexCondensed)
                    }
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        // The tray.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).height(60.dp)) {
            val trayW = maxWidth
            val n = years.size
            // When the years don't fit at 46 dp each, they scroll (owner, 17/12, item 2): whole years only plus a 12 dp edge of
            // the next one, the scroll stops on each year, and the side that hides more years fades out.
            val scrolls = n * 46 > trayW.value + 0.5f
            val keyW = when {
                n == 0 -> trayW
                scrolls -> (trayW - 12.dp) / maxOf(1, ((trayW.value - 12f) / 46f).toInt())
                else -> trayW / n
            }
            val inner = keyW * maxOf(1, n) + (if (scrolls) 12.dp else 0.dp)
            val scroll = androidx.compose.foundation.rememberScrollState()
            val density = androidx.compose.ui.platform.LocalDensity.current
            val keyPx = with(density) { keyW.toPx() }
            val vpPx = with(density) { trayW.toPx() }
            val at = years.indexOf(chosen)
            LaunchedEffect(at, keyPx, n) {
                if (at >= 0 && scrolls) runCatching {
                    // Centred like the editor, then settled on a year's start, as its scroll snap does.
                    val c = (keyPx * (at + 0.5f) - vpPx / 2f).coerceAtLeast(0f)
                    scroll.animateScrollTo((kotlin.math.round(c / keyPx) * keyPx).toInt().coerceIn(0, scroll.maxValue.coerceAtLeast(0)))
                }
            }
            val snap = remember(keyPx, scroll) {
                object : androidx.compose.foundation.gestures.FlingBehavior {
                    override suspend fun androidx.compose.foundation.gestures.ScrollScope.performFling(initialVelocity: Float): Float {
                        val from = scroll.value.toFloat()
                        val to = (kotlin.math.round((from + initialVelocity * 0.12f) / keyPx) * keyPx).coerceIn(0f, scroll.maxValue.toFloat())
                        var last = from
                        androidx.compose.animation.core.animate(from, to, animationSpec = tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { v, _ ->
                            scrollBy(v - last); last = v
                        }
                        return 0f
                    }
                }
            }
            val fadeEnds = Modifier.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }.drawWithContent {
                drawContent()
                if (scrolls) {
                    val l = if (scroll.value > 1) 12.dp.toPx() / size.width else 0f
                    val r = if (scroll.value < scroll.maxValue - 1) 16.dp.toPx() / size.width else 0f
                    drawRect(Brush.horizontalGradient(0f to (if (l > 0f) Color.Transparent else Color.Black), l to Color.Black, 1f - r to Color.Black,
                        1f to (if (r > 0f) Color.Transparent else Color.Black)), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                }
            }
            // The line of light under the tray (B_line), 4 dp past its ends.
            Box(Modifier.offset(x = (-4).dp, y = 40.dp - 0.7.dp).width(trayW + 8.dp).height(1.4.dp).drawBehind {
                val g = Brush.horizontalGradient(0f to Color(0xFF1E5AFF).copy(alpha = 0f), 0.12f to Color(0xFF3C8CFF).copy(alpha = 0.6f), 0.88f to Color(0xFF3C8CFF).copy(alpha = 0.6f), 1f to Color(0xFF1E5AFF).copy(alpha = 0f))
                softShadow(0f, 0f, size.width, size.height, size.height / 2f, 4.dp.toPx(), Color(0xFF3C8CFF).copy(alpha = 0.55f))
                drawRect(g)
            })
            // The tray and its keys.
            Box(Modifier.offset(y = 6.dp).width(trayW).height(34.dp)) {
                TrayShell()
                Box(Modifier.matchParentSize().then(fadeEnds).clip(RoundedCornerShape(12.dp))) {
                    Row(Modifier.horizontalScroll(scroll, enabled = scrolls, flingBehavior = snap).width(inner).fillMaxHeight()) {
                        years.forEachIndexed { i, y -> TrayKey(y, i, n, keyW, y == chosen, counts[y] ?: 0, counts, years, onClick = { pick(y) }) }
                    }
                }
            }
            if (at >= 0) Box(Modifier.width(trayW).height(60.dp).clipToBounds()) {
                val sparkW = keyW.coerceIn(30.dp, 56.dp).let { minOf(it, maxOf(30.dp, keyW - 10.dp)) }
                Box(
                    Modifier.offset { androidx.compose.ui.unit.IntOffset((keyPx * (at + 0.5f) - scroll.value - sparkW.toPx() / 2f).toInt(), (40.7.dp - 2.dp).roundToPx()) }
                        .width(sparkW).height(4.dp)
                        .drawBehind {
                            val c = center
                            softShadow(c.x - size.width / 4f, 0f, c.x + size.width / 4f, size.height, size.height, 5.dp.toPx(), Color(0xFF8CC0FF).copy(alpha = 0.9f))
                            withTransform({ scale(1f, size.height / size.width, pivot = c) }) {
                                val r = size.width / 2f
                                drawCircle(Brush.radialGradient(0f to Color.White, 0.35f to Color(0xFFC8DCFF), 0.65f to Color(0xFF3C8CFF).copy(alpha = 0.6f), 1f to Color.Transparent, center = c, radius = r), r, c)
                            }
                        },
                )
            }
            // The floor: the tray mirrored under its line, faint (.14), fading out; not tappable, scrolls with it.
            Box(
                Modifier.offset(y = 41.4.dp).width(trayW).height(18.6.dp).clipToBounds()
                    .graphicsLayer { alpha = 0.14f; compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(0f to Color.Black, 0.85f to Color.Transparent), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
                    },
            ) {
                Box(Modifier.offset(y = (-1.4).dp).width(trayW).height(34.dp).graphicsLayer { scaleY = -1f }) {
                    TrayShell()
                    Box(Modifier.matchParentSize().clip(RoundedCornerShape(12.dp))) {
                        Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true).width(inner).fillMaxHeight()
                            .offset { androidx.compose.ui.unit.IntOffset(-scroll.value, 0) }) {
                            years.forEachIndexed { i, y -> TrayKey(y, i, n, keyW, y == chosen, counts[y] ?: 0, counts, years, onClick = null) }
                        }
                    }
                }
            }
        }
    }
}

/** The tray's glass shell: dark translucent glass, a thin blue edge, a lit top line, a shade inside at the bottom. */
@Composable
private fun TrayShell() {
    Box(Modifier.fillMaxSize().drawBehind {
        val r = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())
        softShadow(0f, 6.dp.toPx(), size.width, size.height + 6.dp.toPx(), 12.dp.toPx(), 14.dp.toPx(), Color(0xFF00020A).copy(alpha = 0.35f))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF121E3E).copy(alpha = 0.72f), Color(0xFF050B1C).copy(alpha = 0.72f))), cornerRadius = r)
        drawRoundRect(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.25f)), cornerRadius = r)
        val px = 1.dp.toPx()
        drawRoundRect(Color(0xFF8CC0FF).copy(alpha = 0.18f), Offset(px / 2f, px / 2f), androidx.compose.ui.geometry.Size(size.width - px, size.height - px), r,
            style = androidx.compose.ui.graphics.drawscope.Stroke(px))
        drawRect(Color.White.copy(alpha = 0.08f), Offset(r.x, px), androidx.compose.ui.geometry.Size(size.width - 2f * r.x, px))
    })
}

/** One year in the tray: lit from below by how many games it has; the chosen one is a glass lens. */
@Composable
private fun TrayKey(year: Int, i: Int, n: Int, w: androidx.compose.ui.unit.Dp, on: Boolean, count: Int, counts: Map<Int, Int>, years: List<Int>, onClick: (() -> Unit)?) {
    val maxCount = remember(counts, years) { years.maxOfOrNull { counts[it] ?: 0 }?.coerceAtLeast(1) ?: 1 }
    val a = if (on) 0.42f else 0.04f + 0.16f * count / maxCount
    Column(
        Modifier.width(w).fillMaxHeight()
            .then(if (onClick != null) Modifier.clickable(onClickLabel = year.toString()) { com.armsx2.NexusSons.anos(); onClick() } else Modifier)
            .drawBehind {
                // radial-gradient(70% 90% at 50% 100%, rgba(60,140,255,a), transparent 72%)
                val c = Offset(size.width / 2f, size.height)
                withTransform({ scale(1f, (0.9f * size.height) / (0.7f * size.width), pivot = c) }) {
                    val r = 0.7f * size.width
                    drawCircle(Brush.radialGradient(0f to Color(0xFF3C8CFF).copy(alpha = a), 0.72f to Color.Transparent, center = c, radius = r), r, c)
                }
                if (i > 0) drawRect(Color(0xFF8CC0FF).copy(alpha = 0.09f), Offset(0f, 8.dp.toPx()), androidx.compose.ui.geometry.Size(1.dp.toPx(), size.height - 16.dp.toPx()))
                if (on) {
                    // The lens: a glass inset 3 dp, radius 9, a lit edge and a lit top line; a soft glow around it.
                    val g = Offset(size.width / 2f, 28.dp.toPx())
                    withTransform({ scale(1f, 28f / 80f, pivot = g) }) {
                        val r = 40.dp.toPx()
                        drawCircle(Brush.radialGradient(0f to Color(0xFF3C8CFF).copy(alpha = 0.28f), 0.6f to Color(0xFF1450DC).copy(alpha = 0.09f), 1f to Color.Transparent, center = g, radius = r), r, g)
                    }
                    val ins = 3.dp.toPx(); val rr = androidx.compose.ui.geometry.CornerRadius(9.dp.toPx())
                    val sz = androidx.compose.ui.geometry.Size(size.width - 2f * ins, size.height - 2f * ins)
                    drawRoundRect(Color(0xFF8CC0FF).copy(alpha = 0.06f), Offset(ins, ins), sz, rr)
                    drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.09f), 0.5f to Color.Transparent, startY = ins, endY = size.height - ins), Offset(ins, ins), sz, rr)
                    val px = 1.dp.toPx()
                    drawRoundRect(Color(0xFF8CC0FF).copy(alpha = 0.45f), Offset(ins + px / 2f, ins + px / 2f), androidx.compose.ui.geometry.Size(sz.width - px, sz.height - px), rr,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(px))
                    drawRect(Color.White.copy(alpha = 0.18f), Offset(ins + rr.x, ins + px), androidx.compose.ui.geometry.Size(sz.width - 2f * rr.x, px))
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Lines of 1 as in the editor (11/1 and 12.5/1), so the year and its count sit 3 dp apart in the middle of the key.
        Text(year.toString(), fontSize = if (on) 12.5.sp else 11.sp, letterSpacing = 0.2.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            color = if (on) Ink else Ink2, maxLines = 1, softWrap = false, fontFamily = com.armsx2.ui.theme.NexusPlexCondensed,
            modifier = Modifier.cssLine(if (on) 12.5.dp else 11.dp))
        Spacer(Modifier.height(3.dp))
        // 11 sp at least, and the faint blue becomes the readable grey (owner, 19/12, item 6).
        Text(str(if (count == 1) "nexus.library.gameOne" else "nexus.library.gameMany").replace("{n}", count.toString()),
            fontSize = 11.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) Color(0xFF8CC0FF) else SecondaryGrey,
            maxLines = 1, softWrap = false, fontFamily = com.armsx2.ui.theme.NexusPlexCondensed, modifier = Modifier.cssLine(11.dp))
    }
}
