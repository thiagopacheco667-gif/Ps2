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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
 * Library "Vitrine" (owner's reference, 11/12): the selected game presented large — its art blurred
 * behind, the cover sharp at the side, name, platform and region — then a compact bar with its YEAR,
 * GENRE and REGION, then the collection of covers to pick from. Picking a cover changes the whole
 * presentation; picking the one already picked (or "Detalhes") opens its page, "Jogar" starts it.
 *
 * Everything shown is real: the year and genre come from the offline Wikidata indexes (GameGenre),
 * the region from the GameDB; a missing figure reads "Não disponível". No synopsis is shown because
 * the app has none — inventing one is not allowed.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryShowcase(
    games: List<GameInfo>,
    selectedIndex: Int,
    wide: Boolean,
    onSelect: (Int) -> Unit,
    onOpen: (GameInfo) -> Unit,
    onPlay: (GameInfo) -> Unit,
    onDetails: (GameInfo) -> Unit,
) {
    if (games.isEmpty()) return
    val sel = selectedIndex.coerceIn(0, games.lastIndex)
    val game = games[sel]
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
        // ---- The presentation: the largest thing on the screen.
        AnimatedContent(
            targetState = game,
            transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(200)) },
            contentKey = { it.uri },
            label = "showcase-hero",
        ) { g -> ShowcaseHero(g, wide, onOpen, onPlay) }

        Spacer(Modifier.height(12.dp))
        // ---- Year / genre / region: compact, complementary.
        ShowcaseInfoBar(game)

        Spacer(Modifier.height(18.dp))
        // ---- The collection.
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(str("nexus.showcase.collection"), fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Ink, modifier = Modifier.weight(1f))
            Text(
                str("nexus.showcase.count").format(games.size.toString().padStart(2, '0')).uppercase(),
                fontSize = 11.sp, letterSpacing = 3.sp, color = Ink2,
            )
        }
        Spacer(Modifier.height(10.dp))
        val listState = rememberLazyListState()
        // Keep the picked cover in view (pad or touch), with one neighbour to its left.
        LaunchedEffect(sel) { runCatching { listState.animateScrollToItem((sel - 1).coerceAtLeast(0)) } }
        val coverW = if (wide) 96.dp else 100.dp
        val ratio = if (com.armsx2.CoverArtStyle.use3d.value) 0.646f else 0.72f
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(games, key = { _, g -> g.uri.toString() }) { i, g ->
                val on = i == sel
                val lift by animateFloatAsState(if (on) 1.06f else 1f, tween(200), label = "showcase-lift")
                val edge by animateColorAsState(if (on) Blue else Hair, tween(200), label = "showcase-edge")
                val shape = RoundedCornerShape(12.dp)
                Column(Modifier.width(coverW), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .graphicsLayer { scaleX = lift; scaleY = lift; alpha = if (on) 1f else 0.78f }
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
                    Spacer(Modifier.height(8.dp))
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

@Composable
private fun ShowcaseHero(game: GameInfo, wide: Boolean, onOpen: (GameInfo) -> Unit, onPlay: (GameInfo) -> Unit) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(28.dp)
    val height = if (wide) 200.dp else 300.dp // landscape is short: the collection must stay in reach
    val art = remember(game.uri, com.armsx2.CustomCovers.version.value) {
        runCatching { com.armsx2.CustomCovers.fileFor(context, game) }.getOrNull() ?: game.flatCoverUrl ?: game.coverUrl
    }
    Box(
        Modifier.fillMaxWidth().height(height).clip(shape)
            .background(Navy)
            .border(1.5.dp, Brush.verticalGradient(listOf(Blue.copy(alpha = 0.70f), Blue.copy(alpha = 0.25f))), shape),
    ) {
        // The game's own art, blurred, as the light of the card (no blur before Android 12: it is
        // then just kept faint, so it never shows as a sharp second cover).
        coil.compose.AsyncImage(
            model = art,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(34.dp)
                .graphicsLayer { alpha = if (android.os.Build.VERSION.SDK_INT >= 31) 0.62f else 0.22f },
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to Night.copy(alpha = 0.92f), 0.55f to Navy.copy(alpha = 0.62f), 1f to Navy.copy(alpha = 0.20f)),
            ),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Night.copy(alpha = 0.55f))))

        Row(Modifier.fillMaxSize().padding(horizontal = if (wide) 28.dp else 20.dp, vertical = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                Text(str("nexus.showcase.selected").uppercase(), fontSize = 10.sp, letterSpacing = 4.sp, color = Ink2, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(10.dp))
                Text(
                    game.title,
                    fontSize = if (wide) 30.sp else 26.sp, lineHeight = if (wide) 34.sp else 30.sp,
                    fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                val region = game.region
                Text(
                    listOfNotNull("PlayStation 2", region?.let { regionName(it) }).joinToString(" · "),
                    fontSize = 14.sp, color = Blue,
                )
                // A real figure about the player and this game, when there is one.
                val played = remember(game.serial) { com.armsx2.PlayTime.playedSeconds(game.serial) }
                if (played >= 60) {
                    Spacer(Modifier.height(6.dp))
                    Text(str("nexus.showcase.played").format(playedLabel(played)), fontSize = 12.sp, color = Ink2)
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(onClick = { onPlay(game) }, shape = RoundedCornerShape(50), color = Blue) {
                        Row(Modifier.padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Icon(
                                androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_nx_play),
                                contentDescription = null, tint = Night, modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(str("nexus.showcase.play"), color = Night, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                    Surface(
                        onClick = { onOpen(game) }, shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.06f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Hair),
                    ) {
                        Text(str("nexus.showcase.details"), color = Ink, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp))
                    }
                }
            }
            // The artistic presentation's anchor: the cover itself, sharp, with real depth.
            Spacer(Modifier.width(16.dp))
            val ratio = if (com.armsx2.CoverArtStyle.use3d.value) 0.646f else 0.72f
            com.armsx2.ui.nexus.NexusCoverCard(
                game,
                Modifier.fillMaxHeight(0.96f).aspectRatio(ratio),
                radius = 12.dp, elevation = 22.dp,
            )
        }
    }
}

/** Three equal columns — ANO, GÊNERO, REGIÃO — titles centred over their values, thin dividers. */
@Composable
private fun ShowcaseInfoBar(game: GameInfo) {
    val context = LocalContext.current
    val na = str("nexus.ingame.notAvailable")
    val year = remember(game.serial) { com.armsx2.ui.nexus.GameGenre.yearOf(context, game.serial) }
    val genre = remember(game.serial) { com.armsx2.ui.nexus.GameGenre.of(context, game.serial) }
    val region = game.region?.let { regionName(it) }
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(shape)
            .background(Brush.verticalGradient(listOf(Navy.copy(alpha = 0.85f), Night.copy(alpha = 0.75f))))
            .border(1.dp, Hair, shape)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfoCell(str("nexus.showcase.year"), year?.toString() ?: na, Modifier.weight(1f))
        InfoDivider()
        InfoCell(str("nexus.showcase.genre"), genre?.let { str(it.labelKey) } ?: na, Modifier.weight(1f), dot = genre?.color)
        InfoDivider()
        InfoCell(str("nexus.showcase.region"), region ?: na, Modifier.weight(1f))
    }
}

@Composable
private fun InfoCell(label: String, value: String, modifier: Modifier, dot: Color? = null) {
    Column(modifier.padding(horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label.uppercase(), fontSize = 10.sp, letterSpacing = 2.sp, color = Ink2, fontWeight = FontWeight.Medium, maxLines = 1)
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (dot != null) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
                Spacer(Modifier.width(6.dp))
            }
            Text(value, fontSize = 15.sp, color = Ink, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun InfoDivider() {
    Box(Modifier.width(1.dp).fillMaxHeight(0.7f).background(Hair))
}

@Composable
private fun regionName(region: String): String {
    val key = "nexus.region." + region.replace(" ", "")
    val text = str(key)
    return if (text == key) region else text
}

private fun playedLabel(seconds: Long): String {
    val m = seconds / 60
    return if (m >= 60) "${m / 60} h ${(m % 60).toString().padStart(2, '0')} min" else "$m min"
}
