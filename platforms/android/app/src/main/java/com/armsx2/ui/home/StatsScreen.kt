package com.armsx2.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.armsx2.EnglishTitles
import com.armsx2.PlayTime
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.UiNavigator
import com.armsx2.ui.common.GameCoverArt
import com.armsx2.ui.nexus.NexusDivider
import com.armsx2.ui.nexus.NexusIconButton
import com.armsx2.ui.nexus.NexusRow

/**
 * Nexus2: play history for the whole library — total time and the time in each game, most played
 * first, with when it was last played. PlayTime's own records; nothing is estimated. Read once when the page opens.
 */
@Composable
fun StatsScreen(onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val vm: HomeViewModel = viewModel()
    val forceEn = EnglishTitles.enabled.value
    val games = vm.state.value.allGames
    val rev = PlayTime.revision.value
    val perGame = remember(games, rev) {
        games.filter { !it.serial.isNullOrBlank() }
            .distinctBy { it.serial!!.uppercase() }
            .map { it to PlayTime.playedSeconds(it.serial) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
    }
    val totalSecs = perGame.sumOf { it.second }

    Box(
        Modifier.fillMaxSize().background(colors.background).windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            Modifier.fillMaxSize().widthIn(max = 840.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    NexusIconButton(R.drawable.ic_nx_back, str("nexus.common.back"), onClick = onBack)
                    Spacer(Modifier.size(14.dp))
                    Text(str("nexus.stats.title"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable
                    fun Figure(value: String, label: String, modifier: Modifier) = Column(
                        modifier.clip(RoundedCornerShape(14.dp)).background(colors.surface).padding(horizontal = 12.dp, vertical = 12.dp),
                    ) {
                        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 1)
                        Text(label, fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Figure(PlayTime.formatPlayed(totalSecs).ifEmpty { "0m" }, str("nexus.stats.totalTime"), Modifier.weight(1f))
                    Figure(perGame.size.toString(), str("nexus.stats.gamesPlayed"), Modifier.weight(1f))
                }
            }
            if (perGame.isEmpty()) {
                item {
                    Text(
                        str("nexus.stats.empty"),
                        fontSize = 14.sp,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            } else {
                item { Header(str("nexus.stats.perGame")) }
                items(perGame, key = { "g:" + it.first.uri }) { (game, secs) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { UiNavigator.openFrom(AppRoute.GameDetail(game)) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GameCoverArt(game, Modifier.width(40.dp).aspectRatio(0.7f).clip(RoundedCornerShape(6.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(game.displayTitle(forceEn), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(PlayTime.formatLastPlayed(PlayTime.lastPlayedMillis(game.serial)), fontSize = 12.sp, color = colors.onSurfaceVariant)
                        }
                        Text(PlayTime.formatPlayed(secs).ifEmpty { "<1m" }, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp),
    )
}
