// SPDX-License-Identifier: GPL-3.0+
package com.armsx2.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.armsx2.EnglishTitles
import com.armsx2.GameInfo
import com.armsx2.HiddenGames
import com.armsx2.i18n.str
import com.armsx2.ui.common.ArmsBackdrop
import com.armsx2.ui.nexus.Aj
import com.armsx2.ui.nexus.AjIconButton
import com.armsx2.ui.nexus.AjText
import com.armsx2.ui.nexus.ajBackground
import com.armsx2.ui.nexus.ajNight
import com.armsx2.ui.nexus.ajType
import com.armsx2.ui.settings.controllerFocusable

/**
 * Nexus2 (owner, 23/12): the games taken out of the library, each with a button that puts it back. Opened from the end of
 * the library and from Ajustes; before it, a removed game had no way back, because the ⋮ menu that showed them is not
 * drawn while the library has games. Only games whose file is still there are listed.
 */
@Composable
fun RemovedGamesScreen(onBack: () -> Unit, viewModel: HomeViewModel = viewModel()) {
    val removed = viewModel.state.value.allGames.filter(HiddenGames::isHidden)
    RemovedGamesContent(removed, onRestore = { games -> games.forEach { viewModel.setHidden(it, false) } }, onBack = onBack)
}

@Composable
internal fun RemovedGamesContent(removed: List<GameInfo>, onRestore: (List<GameInfo>) -> Unit, onBack: () -> Unit) {
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.ajNight(), typography = MaterialTheme.typography.ajType()) {
        ArmsBackdrop(backgroundLayer = { Box(Modifier.fillMaxSize().ajBackground()) }) {
            AjText {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AjIconButton(com.armsx2.R.drawable.ic_aj_back, str("action.back"),
                            Modifier.controllerFocusable("removed.back", RoundedCornerShape(24.dp), onConfirm = onBack), onBack)
                        Spacer(Modifier.width(14.dp))
                        Text(str("nexus.removed.title"), Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.Medium, color = Aj.Text)
                        if (removed.size > 1) RestorePill(str("nexus.removed.restoreAll"), "removed.all") { onRestore(removed) }
                    }
                    if (removed.isEmpty()) {
                        Column(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(str("nexus.removed.empty"), fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = Aj.Text, textAlign = TextAlign.Center)
                            Text(str("nexus.removed.empty.desc"), Modifier.padding(top = 8.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Aj.Muted, textAlign = TextAlign.Center)
                        }
                    } else LazyColumn(
                        Modifier.fillMaxSize().widthIn(max = 840.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "intro") {
                            Text(str("nexus.removed.intro"), Modifier.padding(start = 10.dp, end = 10.dp, bottom = 6.dp), fontSize = 14.sp, lineHeight = 20.sp, color = Aj.Muted)
                        }
                        itemsIndexed(removed, key = { _, g -> g.uri.toString() }) { i, g -> RemovedGameRow(g, i) { onRestore(listOf(g)) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemovedGameRow(game: GameInfo, index: Int, onRestore: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Aj.CardFill).border(1.dp, Aj.CardBorder, shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LibraryCover(game, Modifier.size(46.dp, 64.dp).clip(RoundedCornerShape(6.dp)))
        Spacer(Modifier.width(14.dp))
        Text(game.displayTitle(EnglishTitles.enabled.value), Modifier.weight(1f), fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium,
            color = Aj.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(12.dp))
        RestorePill(str("nexus.removed.restore"), "removed.game.$index", onRestore)
    }
}

@Composable
private fun RestorePill(text: String, id: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val act = {
        com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.TOGGLE_ON)
        onClick()
    }
    Box(
        Modifier.heightIn(min = 48.dp).controllerFocusable(id, shape, onConfirm = act)
            .clip(shape).background(Aj.ButtonFill).border(1.dp, Aj.SegOnEdge, shape).clickable(onClick = act).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Aj.Soft, maxLines = 1) }
}

/** At the end of the library while some game is out of it: opens [RemovedGamesScreen]. In the library's own glass and letter. */
@Composable
internal fun RemovedGamesKey(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    Box(modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.heightIn(min = 48.dp).clip(shape).background(Color(0xFF0A1430).copy(alpha = 0.88f))
                .border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.35f), shape).clickable(onClick = onClick).padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("${str("nexus.removed.title")} · $count", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color(0xFFC8DCFF), maxLines = 1,
                fontFamily = com.armsx2.ui.theme.NexusPlexCondensed)
        }
    }
}
