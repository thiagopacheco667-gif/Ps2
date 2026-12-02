package com.armsx2.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.EmuState
import com.armsx2.EnglishTitles
import com.armsx2.GameInfo
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.memcard.MemcardCovers
import com.armsx2.memcard.Ps2IconRenderer
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.common.padFocusRing

/** Nexus2: whether the library shows its row of PS2 icons (Library options › Appearance). */
object LibraryIconStrip {
    private const val KEY = "nexus.library.iconStrip"
    val show = mutableStateOf(true)
    private var loaded = false

    fun load() {
        if (loaded) return
        loaded = true
        show.value = runCatching { MainActivityRuntime.prefs.getBoolean(KEY, true) }.getOrDefault(true)
    }

    fun set(on: Boolean) {
        show.value = on
        MainActivityRuntime.prefs.edit().putBoolean(KEY, on).apply()
    }
}

/**
 * Nexus2: the games' PS2 icons in one horizontal row above the library, as the console's browser
 * showed saves.
 *
 * The icons are the original ones the app already reads (MemcardCovers): a save's icon from the
 * player's memory cards, else the icon on the game's own disc, else one from the downloaded icon
 * set. Nothing is fetched or invented for this row, and nothing is written to cards or discs. A
 * game with none gets a plain memory card mark labelled "Generic". Moving only when the library
 * is up with no game loaded, and only when the app's icon animation setting is on.
 */
@Composable
internal fun NexusIconStrip(
    games: List<GameInfo>,
    selectedIndex: Int,
    onOpen: (GameInfo) -> Unit,
    onSeeAll: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val generation = MemcardCovers.generation.intValue
    val animate = MemcardCovers.animate.value &&
        MainActivityRuntime.eState.value == EmuState.STOPPED &&
        !LibraryScreensaver.showing.value && !MemcardIconViewerState.open.value
    val english = EnglishTitles.enabled.value
    val listState = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) runCatching { listState.animateScrollToItem(selectedIndex) }
    }

    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                str("nexus.icons.title"),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
            )
            val shape = RoundedCornerShape(10.dp)
            Text(
                str("nexus.icons.seeAll") + "  →",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                modifier = Modifier.padFocusRing(shape).clip(shape).clickable(onClick = onSeeAll)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        ) {
            itemsIndexed(games, key = { _, g -> g.uri.toString() }) { index, game ->
                val serial = game.serial
                val hasIcon = remember(serial, generation) { MemcardCovers.hasIcon(serial) }
                IconTile(
                    title = game.displayTitle(english),
                    selected = index == selectedIndex,
                    onClick = { onOpen(game) },
                ) {
                    if (hasIcon && serial != null) {
                        AnimatedPs2Icon(
                            key = "strip:${serial.uppercase()}",
                            load = { MemcardCovers.loadIcon(serial) },
                            options = Ps2IconRenderer.Options(background = false, fill = 0.9f),
                            aspect = 1f,
                            maxWidth = 160,
                            animate = animate,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        // No original icon for this game: a plain mark, said to be generic.
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painterResource(R.drawable.ic_nx_card),
                                contentDescription = null,
                                tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(26.dp),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                str("nexus.icons.generic"),
                                fontSize = 9.sp,
                                color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IconTile(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val scale by androidx.compose.animation.core.animateFloatAsState(if (selected) 1.06f else 1f, label = "icon-sel")
    Column(
        Modifier.width(84.dp).semantics { contentDescription = title },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(78.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .padFocusRing(shape)
                .clip(shape)
                .background(if (selected) colors.primary.copy(alpha = 0.16f) else colors.surface.copy(alpha = 0.75f))
                .then(if (selected) Modifier.border(2.dp, colors.primary, shape) else Modifier)
                .clickable(onClick = onClick)
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) { content() }
        Spacer(Modifier.height(5.dp))
        Text(
            title,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            color = if (selected) colors.onBackground else colors.onSurface.copy(alpha = 0.82f),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

