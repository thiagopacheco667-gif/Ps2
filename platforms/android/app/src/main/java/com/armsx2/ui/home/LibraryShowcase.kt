package com.armsx2.ui.home

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.asPaddingValues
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
            // On the owner's 390×844 phone: art and text 372 dp (the collection sits higher, owner 12/12;
            // it was 452), the drawer, the collection the rest.
            val heroH = (maxHeight * (372f / 844f)).coerceIn(280.dp, 440.dp)
            Column(Modifier.fillMaxSize()) {
                Hero(game, filter, onTag, onOpen, wide = false, Modifier.fillMaxWidth().height(heroH))
                // The PS2 front moved to the Memory Card screen (owner's layout, 12/12); here only the
                // slim shelf at the collection's title, so the featured game runs straight into it.
                Spacer(Modifier.height(10.dp))
                Collection(
                    games, shown, sel, filter, { filter = null }, onSelect, onOpen, onDetails, tools,
                    Modifier.weight(1f).heightIn(min = 180.dp).fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                )
            }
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

