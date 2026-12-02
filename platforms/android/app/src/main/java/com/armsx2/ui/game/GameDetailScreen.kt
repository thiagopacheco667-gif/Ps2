package com.armsx2.ui.game

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.runtime.setValue
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.armsx2.Duplicates
import com.armsx2.EnglishTitles
import com.armsx2.Favorites
import com.armsx2.GameInfo
import com.armsx2.PlayTime
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.UiNavigator
import com.armsx2.ui.common.GameCoverArt
import com.armsx2.ui.common.padFocusRing
import com.armsx2.ui.common.rememberInitialFocusRequester
import com.armsx2.ui.home.HomeViewModel
import com.armsx2.ui.nexus.NexusChip
import com.armsx2.ui.nexus.NexusDivider
import com.armsx2.ui.nexus.NexusGameBackdrop
import com.armsx2.ui.nexus.NexusIconButton
import com.armsx2.ui.nexus.NexusPrimaryButton
import com.armsx2.ui.nexus.NexusRow
import com.armsx2.ui.nexus.NexusSecondaryButton
import com.armsx2.ui.nexus.compatLabelKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Nexus2: one game's page. Art on top (the cover, enlarged and blurred, since box art is all the
 * library has), name and the facts the app really knows (region, format, file size), PLAY, the
 * three per-game tools, then one block of information. Sub-screens come back here.
 */
@Composable
fun GameDetailScreen(game: GameInfo, onBack: () -> Unit, viewModel: HomeViewModel = viewModel()) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val forceEn = EnglishTitles.enabled.value
    // Nexus2: work out the game's colour now (once, cached), so its in-game menu opens in it.
    androidx.compose.runtime.LaunchedEffect(game.uri) { com.armsx2.ui.nexus.GameAccent.prefetch(context, game) }
    PlayTime.revision.value
    Favorites.keys.value
    val favorite = Favorites.isFavorite(game)
    val hasSaves by produceState(initialValue = false, game.serial) {
        value = withContext(Dispatchers.IO) {
            runCatching { com.armsx2.ui.saves.SaveCatalog.hasSaves(context, game.serial) }.getOrDefault(false)
        }
    }
    val size by produceState<Long?>(initialValue = null, game.uri) {
        value = withContext(Dispatchers.IO) { fileSize(context, game.uri) }
    }
    val copies = Duplicates.groups(viewModel.state.value.allGames)
        .firstOrNull { group -> group.any { it.uri == game.uri } }?.size ?: 1
    val playFocus = rememberInitialFocusRequester(game.uri)

    Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 720.dp).verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
            NexusGameBackdrop(game, Modifier.fillMaxWidth()) {
                Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        NexusIconButton(R.drawable.ic_nx_back, str("nexus.common.back"), translucent = true, onClick = onBack)
                        Spacer(Modifier.weight(1f))
                        NexusIconButton(
                            if (favorite) R.drawable.ic_nx_heart_filled else R.drawable.ic_nx_heart,
                            str(if (favorite) "nexus.fav.remove" else "nexus.fav.add"),
                            tint = if (favorite) colors.primary else null,
                            translucent = true,
                        ) { viewModel.toggleFavorite(game) }
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 18.dp), contentAlignment = Alignment.Center) {
                        // The cover, lit from behind in the Nexus2 colours.
                        Box(
                            Modifier.width(230.dp).height(250.dp).background(
                                androidx.compose.ui.graphics.Brush.radialGradient(
                                    listOf(androidx.compose.ui.graphics.Color(0xFF35A8FF).copy(alpha = 0.28f), androidx.compose.ui.graphics.Color.Transparent),
                                ),
                            ),
                        )
                        val cshape = RoundedCornerShape(14.dp)
                        GameCoverArt(
                            game,
                            Modifier.width(190.dp).aspectRatio(0.7f).clip(cshape)
                                .border(1.dp, androidx.compose.ui.graphics.Color(0xFF8257FF).copy(alpha = 0.45f), cshape),
                        )
                    }
                }
            }

            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(
                    game.displayTitle(forceEn),
                    fontSize = 28.sp,
                    lineHeight = 33.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    color = colors.onBackground,
                )
                Spacer(Modifier.height(10.dp))
                // Friendly facts only: where the game is from, and whether it plays.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    game.region?.let { r ->
                        val key = "nexus.region." + r.replace(" ", "")
                        val label = str(key).let { if (it == key) r else it }
                        NexusChip((com.armsx2.regionFlagFor(r)?.let { "$it  " } ?: "") + label)
                    }
                    compatLabelKey(game.compatibility)?.let { key ->
                        NexusChip(str(key), accent = if (game.compatibility >= 4) com.armsx2.ui.nexus.NexusColors.Ok else null)
                    }
                }
                Spacer(Modifier.height(20.dp))
                val pshape = RoundedCornerShape(50)
                Row(
                    Modifier.focusRequester(playFocus).fillMaxWidth().height(54.dp).padFocusRing(pshape).clip(pshape)
                        .background(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(androidx.compose.ui.graphics.Color(0xFF8257FF), androidx.compose.ui.graphics.Color(0xFF5B6CFF), androidx.compose.ui.graphics.Color(0xFF35A8FF)),
                            ),
                        )
                        .clickable { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); viewModel.launch(game) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Icon(painterResource(R.drawable.ic_nx_play), null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(str("action.play").uppercase(), fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = androidx.compose.ui.graphics.Color.White)
                }
                if (hasSaves) {
                    Spacer(Modifier.height(10.dp))
                    NexusSecondaryButton(str("nexus.home.fromSave"), Modifier.fillMaxWidth(), icon = R.drawable.ic_nx_save) {
                        UiNavigator.openFrom(AppRoute.SaveManager(focusSerial = game.serial))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTile(R.drawable.ic_nx_settings, str("nexus.game.settings"), Modifier.weight(1f)) {
                        UiNavigator.openFrom(AppRoute.Settings(game = game))
                    }
                    ActionTile(R.drawable.ic_nx_save, str("nexus.game.saveStates"), Modifier.weight(1f)) {
                        UiNavigator.openFrom(AppRoute.SaveManager(focusSerial = game.serial))
                    }
                    ActionTile(R.drawable.ic_nx_card, str("nexus.game.memoryCard"), Modifier.weight(1f)) {
                        UiNavigator.openFrom(AppRoute.MemoryCardManager(game))
                    }
                }

                // Your history with this game, as three cards.
                val played = PlayTime.formatPlayed(PlayTime.playedSeconds(game.serial))
                val last = PlayTime.formatLastPlayed(PlayTime.lastPlayedMillis(game.serial))
                val ach = PlayTime.achievements(game.serial)
                val unsupported = PlayTime.achievementsUnsupported(game.serial)
                Spacer(Modifier.height(22.dp))
                Text(str("nexus.game.yourHistory"), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(R.drawable.ic_nx_gauge, played.ifEmpty { str("nexus.game.never") }, str("nexus.game.playTime"), Modifier.weight(1f))
                    StatCard(R.drawable.ic_nx_refresh, last.ifEmpty { str("nexus.game.never") }, str("nexus.game.lastPlayed"), Modifier.weight(1f))
                    StatCard(
                        R.drawable.ic_trophy,
                        when {
                            unsupported -> str("nexus.ach.unsupported")
                            ach != null -> "${ach.softcore}/${ach.total}"
                            else -> "—"
                        },
                        str("nexus.game.achievements"),
                        Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            val completedAt = GameCompletionState(game.serial)
            NexusRow(
                str("nexus.game.completion"),
                description = str(if (completedAt > 0L) "nexus.game.completion.unmark" else "nexus.game.completion.mark"),
                value = if (completedAt > 0L) str("nexus.game.completion.manual").replace("{date}", PlayTime.formatLastPlayed(completedAt))
                    else str("nexus.game.completion.unverified"),
                valueColor = if (completedAt > 0L) com.armsx2.ui.nexus.NexusColors.Ok else null,
                onClick = { com.armsx2.GameCompletion.set(game.serial, completedAt <= 0L) },
            )

            // The technical facts, folded away: still all here, just not the first thing you read.
            var techOpen by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
            NexusDivider()
            NexusRow(str("nexus.game.technical"), chevron = true, onClick = { techOpen = !techOpen })
            if (techOpen) {
                game.serial?.takeIf { it.isNotBlank() }?.let {
                    NexusDivider(); NexusRow(str("nexus.ingame.serial"), value = it)
                }
                if (game.extension.isNotBlank()) { NexusDivider(); NexusRow(str("nexus.game.format"), value = game.extension) }
                size?.let { NexusDivider(); NexusRow(str("nexus.home.fileSize"), value = formatSize(it)) }
                if (copies > 1) { NexusDivider(); NexusRow(str("nexus.game.copies"), value = copies.toString()) }
                NexusDivider()
                NexusRow(str("nexus.game.bios"), chevron = true, onClick = { UiNavigator.openFrom(AppRoute.BiosManager(game)) })
            }
        }
    }
}

@Composable
private fun StatCard(@DrawableRes icon: Int, value: String, label: String, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(colors.surface)
            .border(1.dp, androidx.compose.ui.graphics.Color(0xFF3A4A8A).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp),
    ) {
        androidx.compose.material3.Icon(painterResource(icon), null, tint = colors.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(8.dp))
        Text(value, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(label, fontSize = 11.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal fun fileSize(context: Context, uri: Uri): Long? = runCatching {
    when (uri.scheme) {
        "content" -> context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
        "file", null -> uri.path?.let(::File)?.takeIf { it.isFile }?.length()
        else -> null
    }
}.getOrNull()?.takeIf { it > 0 }

internal fun formatSize(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> "%.1f GB".format(bytes / 1_073_741_824.0)
    else -> "%.0f MB".format(bytes / 1_048_576.0)
}

@Composable
private fun ActionTile(@DrawableRes icon: Int, label: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.height(88.dp).padFocusRing(shape).clip(shape).background(colors.surface).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(8.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun GameCompletionState(serial: String?): Long {
    PlayTime.revision.value
    return com.armsx2.GameCompletion.markedAt(serial)
}
