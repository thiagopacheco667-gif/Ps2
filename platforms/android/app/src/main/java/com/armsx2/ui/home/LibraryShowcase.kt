package com.armsx2.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
 * Library "Vitrine" (owner's reference, 11/12), laid out like a console screen: it does NOT scroll as a
 * page. The memory card, the presentation of the selected game and the YEAR · GENRE · REGION bar hold
 * still; only the collection of covers below (beside, in landscape) scrolls, vertically, inside its own
 * fixed area. Picking a cover changes the presentation; picking it again (or "Detalhes") opens its
 * page; "Jogar" starts it; holding a cover opens its menu.
 *
 * Fills the height it is given. Portrait stacks everything and gives the collection what is left
 * (never less than one row and a half of covers); landscape, which is too short to stack, puts the
 * presentation on the left and the collection on the right.
 *
 * Everything shown is real: year and genre from the offline Wikidata indexes (GameGenre), region from
 * the GameDB, cards counted in the cards folder; a missing figure reads "Não disponível". No synopsis:
 * the app has none, and inventing one is not allowed.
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
) {
    if (games.isEmpty()) return
    val sel = selectedIndex.coerceIn(0, games.lastIndex)
    val game = games[sel]
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight && maxWidth >= 560.dp
        // The owner's layout (editor, 11/12), on a 390×844 phone: top row 66 dp (memory card 128 +
        // the info bar beside it), the art card 300 dp, the collection to the bottom; 14 dp gutters,
        // 10 dp between blocks. The art takes the same share of the height on other screens.
        val topRow = @Composable {
            Row(Modifier.fillMaxWidth().height(66.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MemoryCardTile(Modifier.weight(0.36f).fillMaxHeight())
                ShowcaseInfoBar(game, Modifier.weight(0.64f).fillMaxHeight())
            }
        }
        if (landscape) {
            Row(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp)) {
                Column(Modifier.weight(0.56f).fillMaxHeight()) {
                    topRow()
                    Spacer(Modifier.height(10.dp))
                    Hero(game, Modifier.weight(1f).fillMaxWidth(), wide = true, onOpen)
                }
                Spacer(Modifier.width(14.dp))
                Collection(games, sel, onSelect, onOpen, onDetails, filters, Modifier.weight(0.44f).fillMaxHeight())
            }
        } else {
            val heroH = (maxHeight * (300f / 844f)).coerceIn(240.dp, 340.dp)
            Column(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp)) {
                topRow()
                Spacer(Modifier.height(10.dp))
                Hero(game, Modifier.fillMaxWidth().height(heroH), wide = false, onOpen)
                Spacer(Modifier.height(12.dp))
                Collection(games, sel, onSelect, onOpen, onDetails, filters, Modifier.weight(1f).heightIn(min = 190.dp).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Hero(game: GameInfo, modifier: Modifier, wide: Boolean, onOpen: (GameInfo) -> Unit) {
    AnimatedContent(
        targetState = game,
        transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(200)) },
        contentKey = { it.uri },
        modifier = modifier,
        label = "showcase-hero",
    ) { g -> ShowcaseHero(g, wide, onOpen) }
}

/**
 * The collection: its title and count, the library's filters, and the covers in a vertical grid that
 * scrolls on its own — the only thing on this screen that moves. Columns follow the width; the pad's
 * Up/Down step is told the real column count.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Collection(
    games: List<GameInfo>,
    sel: Int,
    onSelect: (Int) -> Unit,
    onOpen: (GameInfo) -> Unit,
    onDetails: (GameInfo) -> Unit,
    filters: @Composable () -> Unit,
    modifier: Modifier,
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(str("nexus.showcase.collection"), fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Ink, modifier = Modifier.weight(1f))
            Text(
                str("nexus.showcase.count").format(games.size.toString().padStart(2, '0')).uppercase(),
                fontSize = 11.sp, letterSpacing = 3.sp, color = Ink2,
            )
        }
        filters()
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val gap = 10.dp
            val minCover = 92.dp
            // Three covers a row, as in the owner's layout; more only where the pane is much wider.
            val cols = ((maxWidth + gap) / (minCover + gap)).toInt().coerceIn(3, 8).let { if (maxWidth < 520.dp) 3 else it }
            LaunchedEffect(cols) { HomeInputController.setColumnCount(cols) }
            val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            // Keep the picked cover in view (pad or touch) — only the grid moves, never the page.
            LaunchedEffect(sel) {
                val vis = gridState.layoutInfo.visibleItemsInfo
                val shown = vis.any { it.index == sel && it.offset.y >= 0 &&
                    it.offset.y + it.size.height <= gridState.layoutInfo.viewportEndOffset }
                if (!shown) runCatching { gridState.animateScrollToItem(sel) }
            }
            val ratio = if (com.armsx2.CoverArtStyle.use3d.value) 0.646f else 0.72f
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(cols),
                state = gridState,
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(games.size, key = { games[it].uri.toString() }) { i ->
                    val g = games[i]
                    val on = i == sel
                    val lift by animateFloatAsState(if (on) 1.05f else 1f, tween(200), label = "showcase-lift")
                    val edge by animateColorAsState(if (on) Blue else Hair, tween(200), label = "showcase-edge")
                    val shape = RoundedCornerShape(12.dp)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .graphicsLayer { scaleX = lift; scaleY = lift; alpha = if (on) 1f else 0.8f }
                                .fillMaxWidth()
                                .aspectRatio(ratio)
                                .clip(shape)
                                .border(if (on) 2.dp else 1.dp, edge, shape)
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

/**
 * The memory card, as on the reference: a small card-shaped tile with the real number of cards in the
 * app's cards folder (read off the main thread); a tap opens the memory card manager.
 */
@Composable
private fun MemoryCardTile(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val cards by androidx.compose.runtime.produceState<Int?>(null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                com.armsx2.MemoryCardBackup.cardsDir(context).listFiles()?.count { f ->
                    (f.isFile && f.name.endsWith(".ps2", ignoreCase = true)) || f.isDirectory
                } ?: 0
            }.getOrNull()
        }
    }
    // 3D with interaction (owner's request): the card leans as you drag a finger across it and
    // springs back on release; a tap opens the memory card manager. One short sway as it appears;
    // nothing moves at rest.
    val tilt = remember { androidx.compose.animation.core.Animatable(-14f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(Unit) {
        tilt.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 120f))
    }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.clip(shape)
            .background(Navy.copy(alpha = 0.9f))
            .border(1.dp, Hair, shape)
            .clickable { com.armsx2.navigation.UiNavigator.openFrom(com.armsx2.navigation.AppRoute.MemoryCardManager()) }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Canvas(
            Modifier.fillMaxHeight().aspectRatio(0.78f)
                .graphicsLayer {
                    rotationY = tilt.value
                    rotationX = -tilt.value * 0.25f
                    cameraDistance = 9f * density
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = { scope.launch { tilt.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 160f)) } },
                        onDragCancel = { scope.launch { tilt.animateTo(0f) } },
                    ) { _, dx -> scope.launch { tilt.snapTo((tilt.value + dx * 0.35f).coerceIn(-40f, 40f)) } }
                },
        ) { drawMemoryCard() }
        Spacer(Modifier.width(10.dp))
        Column {
            Text("MEMORY CARD", fontSize = 9.sp, letterSpacing = 2.sp, color = Ink2, fontWeight = FontWeight.Medium, maxLines = 2, lineHeight = 12.sp)
            Text(
                cards?.let { str(if (it == 1) "nexus.home.q.card1" else "nexus.home.q.cardsN").replace("{n}", it.toString()) }
                    ?: str("nexus.ingame.notAvailable"),
                fontSize = 12.sp, color = Ink, maxLines = 1,
            )
        }
    }
}

/** A PS2-style memory card drawn front-on: dark body with a sheen, the label window, the contacts. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMemoryCard() {
    val w = size.width; val h = size.height; val r = w * 0.06f
    val body = androidx.compose.ui.graphics.Path().apply {
        moveTo(r, 0f); lineTo(w * 0.74f, 0f); lineTo(w, h * 0.18f); lineTo(w, h - r)
        quadraticTo(w, h, w - r, h); lineTo(r, h); quadraticTo(0f, h, 0f, h - r); lineTo(0f, r); quadraticTo(0f, 0f, r, 0f); close()
    }
    translate(w * 0.03f, h * 0.03f) { drawPath(body, Color.Black.copy(alpha = 0.45f)) }
    drawPath(body, Brush.linearGradient(listOf(Color(0xFF3A3F4A), Color(0xFF1D2129), Color(0xFF0E1015)), end = androidx.compose.ui.geometry.Offset(w, h)))
    drawRoundRect(Color(0xFF0B0D12), topLeft = androidx.compose.ui.geometry.Offset(w * 0.15f, h * 0.14f),
        size = androidx.compose.ui.geometry.Size(w * 0.62f, h * 0.40f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
    drawRoundRect(Blue.copy(alpha = 0.55f), topLeft = androidx.compose.ui.geometry.Offset(w * 0.24f, h * 0.30f),
        size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.05f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.03f))
    for (k in 0 until 7) {
        drawRoundRect(Color(0xFF2A2F3A), topLeft = androidx.compose.ui.geometry.Offset(w * (0.15f + k * 0.09f), h * 0.84f),
            size = androidx.compose.ui.geometry.Size(w * 0.05f, h * 0.08f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.01f))
    }
    drawPath(body, Brush.verticalGradient(0f to Color.White.copy(alpha = 0.30f), 0.4f to Color.Transparent))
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
 * The presentation: the game's ART filling the card — its title screen (GameArt) — under a soft
 * gradient for the text. No box cover here (owner's request); when the game has no title screen in
 * the set, its cover, blurred, gives the card its light instead.
 */
@Composable
private fun ShowcaseHero(game: GameInfo, wide: Boolean, onOpen: (GameInfo) -> Unit) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(28.dp)
    val urls = remember(game.uri) { com.armsx2.ui.nexus.GameArt.urlsFor(context, game) }
    var tryIndex by remember(game.uri) { androidx.compose.runtime.mutableIntStateOf(0) }
    var artShown by remember(game.uri) { androidx.compose.runtime.mutableStateOf(false) }
    val cover = remember(game.uri, com.armsx2.CustomCovers.version.value) {
        runCatching { com.armsx2.CustomCovers.fileFor(context, game) }.getOrNull() ?: game.flatCoverUrl ?: game.coverUrl
    }
    val about by androidx.compose.runtime.produceState<com.armsx2.ui.nexus.GameAbout.About?>(null, game.serial) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.armsx2.ui.nexus.GameAbout.of(context, game.serial) }
    }
    Box(
        Modifier.fillMaxSize().clip(shape)
            .background(Navy)
            .border(1.dp, Blue.copy(alpha = 0.53f), shape)
            // The whole card opens the game's page (Play lives there): no button on the art.
            .clickable { onOpen(game) },
    ) {
        // The game's illustration, large (owner's reference: key art behind the title). Of the art the
        // app has, the cover's illustration is the real one, so it is shown big and sharp, cropped to its
        // middle and a little enlarged: the "PlayStation 2" band at the top and the rating and publisher
        // marks at the corners fall outside the card. The title screen (GameArt) only stands in for a game
        // with no cover, since it carries "Press Start" and copyright lines.
        var coverFailed by remember(cover) { androidx.compose.runtime.mutableStateOf(cover == null) }
        if (!coverFailed) {
            coil.compose.AsyncImage(
                model = cover, contentDescription = null, contentScale = ContentScale.Crop,
                alignment = androidx.compose.ui.BiasAlignment(0f, -0.1f),
                onError = { coverFailed = true },
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.14f; scaleY = 1.14f },
            )
        } else {
            urls.getOrNull(tryIndex)?.let { url ->
                coil.compose.AsyncImage(
                    model = url, contentDescription = null, contentScale = ContentScale.Crop,
                    onSuccess = { artShown = true },
                    onError = { if (tryIndex < urls.lastIndex) tryIndex++ },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        // Text side darker, art side clear; a little night at the bottom for the buttons.
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to Night.copy(alpha = 0.80f), 0.45f to Night.copy(alpha = 0.35f), 1f to Color.Transparent),
            ),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Night.copy(alpha = 0.88f))))

        // Bottom gradient for the text, a little from the left too (as laid out by the owner).
        Column(
            Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(str("nexus.showcase.selected").uppercase(), fontSize = 10.sp, letterSpacing = 4.sp, color = Ink2, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(
                game.title,
                fontSize = if (wide) 26.sp else 28.sp, lineHeight = if (wide) 30.sp else 32.sp,
                fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val a = about
            if (a?.synopsis != null) {
                Spacer(Modifier.height(10.dp))
                Text(a.synopsis, fontSize = 12.sp, lineHeight = 17.sp, color = Color(0xFFD5E2F7), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (a?.credits != null) {
                Spacer(Modifier.height(8.dp))
                Text(a.credits, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Blue, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Three equal columns — ANO, GÊNERO, REGIÃO — titles centred over their values, thin dividers. */
@Composable
private fun ShowcaseInfoBar(game: GameInfo, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val na = str("nexus.ingame.notAvailable")
    val year = remember(game.serial) { com.armsx2.ui.nexus.GameGenre.yearOf(context, game.serial) }
    val genre = remember(game.serial) { com.armsx2.ui.nexus.GameGenre.of(context, game.serial) }
    val region = game.region?.let { regionName(it) }
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.clip(shape).background(Navy.copy(alpha = 0.9f)).border(1.dp, Hair, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfoCell(str("nexus.showcase.year"), year?.toString() ?: na, Modifier.weight(1f))
        InfoDivider()
        InfoCell(str("nexus.showcase.genre"), genre?.let { str(it.labelKey) } ?: na, Modifier.weight(1f))
        InfoDivider()
        InfoCell(str("nexus.showcase.region"), region ?: na, Modifier.weight(1f))
    }
}

@Composable
private fun InfoCell(label: String, value: String, modifier: Modifier, dot: Color? = null) {
    Column(modifier.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label.uppercase(), fontSize = 9.sp, letterSpacing = 2.sp, color = Ink2, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (dot != null) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(6.dp))
            }
            // "Não disponível" is long for a third of the bar: it gets two small lines instead of a cut.
            val missing = value == str("nexus.ingame.notAvailable")
            Text(
                value, fontSize = if (missing) 10.sp else 13.sp, lineHeight = if (missing) 12.sp else 16.sp,
                color = if (missing) Ink2 else Ink, fontWeight = FontWeight.Medium,
                maxLines = if (missing) 2 else 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun InfoDivider() {
    Box(Modifier.width(1.dp).fillMaxHeight(0.5f).background(Hair))
}

@Composable
private fun regionName(region: String): String {
    val key = "nexus.region." + region.replace(" ", "")
    val text = str(key)
    return if (text == key) region else text
}

