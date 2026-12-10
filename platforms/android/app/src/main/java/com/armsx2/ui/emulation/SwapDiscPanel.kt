package com.armsx2.ui.emulation

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.GameInfo
import com.armsx2.i18n.str
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.common.GameCoverArt
import com.armsx2.ui.settings.controllerFocusable

/** Nexus2: "Trocar disco" opens this list of the library instead of the system file picker. */
internal object SwapDiscPanel {
    val open = mutableStateOf(false)
    const val LAYER = "menu.discs"
}

/**
 * The library, to swap the disc or switch game from the in-game menu — laid out sideways, as a shelf
 * of covers you scroll across (the in-game screens are landscape; the app's own library is a grid).
 *
 * Laid out as a carousel (see [DiscCarousel]). The "Iniciar" pill under a cover always boots it as a new
 * game. Tapping a cover of ANOTHER game boots it (launchGame stops the running one first). Putting a
 * different game's disc under a running one (NativeApp.changeDisc) leaves the running game reading
 * the wrong disc — a black screen — so that swap is only done for another disc of the SAME game
 * ("Disc 1" / "Disc 2", see [isSiblingDisc]), where the running game keeps going, as multi-disc games
 * need; there "Iniciar" under the cover boots it as a new game instead. "Procurar arquivo" keeps the
 * old picker, for a disc that is not in the library.
 */
@Composable
internal fun SwapDiscList(onClose: () -> Unit, onResumeMenu: () -> Unit) {
    val context = LocalContext.current
    val games by produceState<List<GameInfo>?>(null) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                com.armsx2.data.library.GameLibraryRepository(context.applicationContext).loadCached().games
            }.getOrDefault(emptyList())
                .sortedBy { (it.titleSort.ifBlank { it.title }).lowercase() }
        }
    }
    val current = MainActivityRuntime.currentGame.value
    // The disc in the drive first, then the rest in order.
    val list = games?.let { all -> all.filter { it.uri == current?.uri } + all.filter { it.uri != current?.uri } }
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        when {
            list == null -> Text(str("nexus.discs.loading"), fontSize = 13.sp, color = Nx.Text2, modifier = Modifier.padding(horizontal = 20.dp, vertical = 30.dp))
            list.isEmpty() -> Text(str("nexus.discs.empty"), fontSize = 13.sp, color = Nx.Text2, modifier = Modifier.padding(horizontal = 20.dp, vertical = 30.dp))
            else -> DiscCarousel(list, current, onClose, onResumeMenu)
        }
        // Old behaviour, still reachable: a disc that is not in the library.
        val browse = { onClose(); MainActivityRuntime.promptSwapDisc() }
        Surface(
            onClick = browse,
            modifier = Modifier.padding(start = 16.dp, top = 6.dp)
                .controllerFocusable("discs.browse", RoundedCornerShape(50), onConfirm = browse),
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.045f),
            border = BorderStroke(1.dp, Nx.Edge),
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(
                    androidx.compose.ui.res.painterResource(com.armsx2.R.drawable.ic_nx_folder),
                    contentDescription = null, tint = Nx.Blue, modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(str("nexus.discs.browse"), fontSize = 12.sp, color = Nx.Text)
            }
        }
    }
}

private val ShelfItemW = 118.dp
private val ShelfGap = 14.dp

/**
 * The shelf as a carousel. The card at the centre is full size and full light; the ones either side
 * recede (smaller, dimmer) the farther they are from it (see [DiscShelfItem]). The row pads both ends so
 * the first and the last card can reach the centre, and when a swipe comes to rest the nearest card
 * glides to the centre. A plain Row, not a LazyRow, on purpose: every card stays composed, so the pad's
 * navigation (controllerFocusable registers each one) still finds them all.
 */
@Composable
private fun DiscCarousel(list: List<GameInfo>, current: GameInfo?, onClose: () -> Unit, onResumeMenu: () -> Unit) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val stepPx = with(density) { (ShelfItemW + ShelfGap).toPx() }
    // When the scroll comes to rest, glide the nearest card to the centre. Item i sits at the centre
    // when the scroll is i * step, because the side padding is half the free width.
    LaunchedEffect(scroll, stepPx, list.size) {
        snapshotFlow { scroll.isScrollInProgress }.collect { moving ->
            if (!moving) {
                val i = (scroll.value / stepPx).roundToInt().coerceIn(0, list.lastIndex)
                val target = (i * stepPx).roundToInt().coerceIn(0, scroll.maxValue)
                if (target != scroll.value) {
                    // A new touch interrupts the glide; that is not an error.
                    runCatching {
                        scroll.animateScrollTo(target, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                    }
                }
            }
        }
    }
    // BoxWithConstraints gives the width in the same pass, so the first card opens already centred
    // (a measured-size state would show it at the left for a frame and then jump).
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val sidePad = with(density) { ((constraints.maxWidth - ShelfItemW.toPx()) / 2f).coerceAtLeast(16.dp.toPx()).toDp() }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(scroll)
                .padding(start = sidePad, end = sidePad, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(ShelfGap),
            verticalAlignment = Alignment.Top,
        ) {
            list.forEachIndexed { i, g ->
                DiscShelfItem(g, i, scroll, inUse = current?.uri == g.uri, sibling = isSiblingDisc(current, g), onClose, onResumeMenu)
            }
        }
    }
}

/** One cover on the shelf: lifts and takes the accent edge when the pad is on it. */
@Composable
private fun DiscShelfItem(g: GameInfo, index: Int, scroll: ScrollState, inUse: Boolean, sibling: Boolean, onClose: () -> Unit, onResumeMenu: () -> Unit) {
    // A file:// URI has to reach the core as a plain path: toString() keeps the %20 of
    // "Metal%20Slug..." and the core then looks for a file with that literal name ("does not
    // exist"). nativePath() decodes it (content:// stays a URI), the same as the library, Settings
    // and the shortcuts do.
    val path = com.armsx2.DiscIdentity.nativePath(g.uri)
    // Both play the disc scene (the chosen disc dropping into the console and spinning up) over the
    // game while the swap or the boot runs; the scene only draws, it does not wait for either.
    val swap = { onClose(); onResumeMenu(); com.armsx2.ui.nexus.DiscSwapAnim.play(g); MainActivityRuntime.swapDiscTo(path) }
    val boot = { onClose(); onResumeMenu(); com.armsx2.ui.nexus.DiscSwapAnim.play(g); MainActivityRuntime.launchGame(path, g) }
    // Another disc of the running game: swap it in. Any other game: start it.
    val tap = if (sibling) swap else boot
    val id = "discs.${g.uri}"
    val focused = com.armsx2.ui.settings.SettingsControllerNav.isSelected(id)
    val lift by androidx.compose.animation.core.animateFloatAsState(if (focused) 1.06f else 1f, androidx.compose.animation.core.tween(160), label = "shelf-lift")
    val shape = RoundedCornerShape(12.dp)
    val stepPx = with(LocalDensity.current) { (ShelfItemW + ShelfGap).toPx() }
    // The pad on this card (its cover or its "Iniciar") brings it to the centre of the carousel.
    val padHere = focused || com.armsx2.ui.settings.SettingsControllerNav.isSelected("$id.boot")
    LaunchedEffect(padHere) {
        if (padHere) runCatching {
            scroll.animateScrollTo(
                (index * stepPx).roundToInt().coerceIn(0, scroll.maxValue),
                androidx.compose.animation.core.tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            )
        }
    }
    Column(
        Modifier.width(ShelfItemW)
            .graphicsLayer {
                // Carousel: full size and light at the centre, receding with the distance from it.
                // Read inside the layer block, so scrolling only redraws this layer; nothing recomposes.
                val d = abs(index * stepPx - scroll.value) / stepPx
                val k = 1f - (d / 2f).coerceIn(0f, 1f)
                val e = k * k * (3f - 2f * k)
                val sc = 0.82f + 0.18f * e
                scaleX = sc
                scaleY = sc
                alpha = 0.55f + 0.45f * e
                transformOrigin = TransformOrigin(0.5f, 0.35f)
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .graphicsLayer { scaleX = lift; scaleY = lift }
                .width(ShelfItemW).height(162.dp)
                .shadow(if (focused) 14.dp else 6.dp, shape)
                .clip(shape)
                .border(if (inUse || focused) 2.dp else 1.dp, if (inUse || focused) Nx.Blue else Nx.Edge, shape)
                .controllerFocusable(id, shape, onConfirm = { if (!inUse) tap() })
                .clickable(enabled = !inUse, onClick = tap),
        ) {
            GameCoverArt(g, Modifier.fillMaxSize())
            if (inUse) {
                Text(
                    str("nexus.discs.inUse"),
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Nx.Night.copy(alpha = 0.78f)).padding(vertical = 4.dp),
                    fontSize = 10.sp, color = Nx.Blue, fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            g.title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Nx.Text, maxLines = 2,
            overflow = TextOverflow.Ellipsis, lineHeight = 15.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.height(32.dp),
        )
        // "Iniciar" under every cover but the one already in the drive: boots it as a new game.
        if (!inUse) {
            Spacer(Modifier.height(4.dp))
            Surface(
                onClick = boot,
                modifier = Modifier.controllerFocusable("$id.boot", RoundedCornerShape(50), onConfirm = boot),
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                border = BorderStroke(1.dp, Nx.Edge),
            ) {
                Text(str("nexus.discs.boot"), modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp), fontSize = 11.sp, color = Nx.Text2)
            }
        }
    }
}

/**
 * True when [other] is another disc of the game that is running ("Rogue Galaxy (Disc 1)" and
 * "Rogue Galaxy (Disc 2)"): the only case where swapping the disc under the running game makes
 * sense. Both titles must carry a disc marker and be the same once it is taken out, so a one-disc
 * game never counts and is started instead.
 */
private fun isSiblingDisc(current: GameInfo?, other: GameInfo): Boolean {
    if (current == null || current.uri == other.uri) return false
    val a = discBase(current.title) ?: return false
    val b = discBase(other.title) ?: return false
    return a == b
}

// Also the GameDB / Redump forms "[Disc1of2]", "Disc 1 of 2", "CD 2/3" (the old pattern needed a word
// break right after the number, so "Disc1of2" never matched and Xenosaga's discs were not siblings).
private val DiscMarker = Regex("""[\s\-–(\[]*\b(disc|disk|cd|dvd)\s*([0-9]+|[ivx]+)(\s*(of|/)\s*[0-9]+)?(?![a-z0-9])[)\]]?""", RegexOption.IGNORE_CASE)

/** The title without its disc marker, lower-cased and without punctuation; null if it has no marker. */
private fun discBase(title: String): String? {
    if (!DiscMarker.containsMatchIn(title)) return null
    return DiscMarker.replace(title, " ").lowercase()
        .replace(Regex("[^a-z0-9]+"), " ").trim().takeIf { it.isNotEmpty() }
}
