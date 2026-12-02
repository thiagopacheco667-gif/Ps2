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
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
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

    val glassFill = androidx.compose.ui.graphics.Color(0xFF78AAFF).copy(alpha = 0.20f)
    val glassEdge = androidx.compose.ui.graphics.Color(0xFFB4D2FF).copy(alpha = 0.70f)
    val panelFill = androidx.compose.ui.graphics.Color(0xFF285096).copy(alpha = 0.18f)
    val panelEdge = androidx.compose.ui.graphics.Color(0xFF96C3FF).copy(alpha = 0.25f)
    val labelBlue = androidx.compose.ui.graphics.Color(0xFF8FB6F0)
    PlayTime.revision.value
    // Real figures only: this game's time against the most played game of the library, and its
    // sessions of the last seven days from PlayTime's session log.
    val allGames = viewModel.state.value.allGames
    val secs = PlayTime.playedSeconds(game.serial)
    val maxSecs = remember(allGames, PlayTime.revision.value) {
        allGames.mapNotNull { it.serial }.distinct().maxOfOrNull { PlayTime.playedSeconds(it) } ?: 0L
    }
    val week = remember(game.serial, PlayTime.revision.value) {
        val dayMs = 24L * 60 * 60 * 1000
        val today = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val days = LongArray(7)
        PlayTime.sessions().filter { it.serial.equals(game.serial, ignoreCase = true) }.forEach { sn ->
            // 0 = today, 1 = yesterday, … counted back from midnight.
            val daysAgo = if (sn.startWall >= today) 0 else ((today - sn.startWall - 1) / dayMs + 1).toInt()
            val idx = 6 - daysAgo
            if (idx in 0..6) days[idx] += sn.seconds
        }
        days
    }
    val badges by produceState<List<com.armsx2.RaLibrary.Badge>?>(null, game.serial) {
        value = withContext(Dispatchers.IO) { runCatching { com.armsx2.RaLibrary.badgesFor(context, game.serial) }.getOrNull() }
    }
    val ach = PlayTime.achievements(game.serial)
    val unsupported = PlayTime.achievementsUnsupported(game.serial)

    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF0A1F47), androidx.compose.ui.graphics.Color(0xFF050E24), androidx.compose.ui.graphics.Color(0xFF02060F)))), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 720.dp).verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
            // Banner: the cover enlarged and blurred behind, the cover itself in front.
            Box(Modifier.fillMaxWidth().height(330.dp)) {
                GameCoverArt(game, Modifier.fillMaxSize().blur(22.dp).graphicsLayer { alpha = 0.7f })
                Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(androidx.compose.ui.graphics.Color(0x33050E24), androidx.compose.ui.graphics.Color(0xF2050E24)),
                        ),
                    ),
                )
                Row(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(horizontal = 12.dp, vertical = 10.dp)) {
                    NexusIconButton(R.drawable.ic_nx_back, str("nexus.common.back"), translucent = true, onClick = onBack)
                    Spacer(Modifier.weight(1f))
                    NexusIconButton(
                        if (favorite) R.drawable.ic_nx_heart_filled else R.drawable.ic_nx_heart,
                        str(if (favorite) "nexus.fav.remove" else "nexus.fav.add"),
                        tint = if (favorite) colors.primary else null,
                        translucent = true,
                    ) { viewModel.toggleFavorite(game) }
                }
                Row(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 22.dp, end = 22.dp, bottom = 20.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    val cshape = RoundedCornerShape(10.dp)
                    GameCoverArt(game, Modifier.width(120.dp).aspectRatio(0.7f), whole = true)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(game.displayTitle(forceEn), fontSize = 23.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis, color = androidx.compose.ui.graphics.Color.White)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            game.region?.let { r ->
                                val key = "nexus.region." + r.replace(" ", "")
                                val label = str(key).let { if (it == key) r else it }
                                Ps2Tag((com.armsx2.regionFlagFor(r)?.let { "$it " } ?: "") + label, androidx.compose.ui.graphics.Color(0xFFCFE0FF))
                            }
                            compatLabelKey(game.compatibility)?.let { key -> Ps2Tag(str(key), androidx.compose.ui.graphics.Color(0xFF9FE6C2)) }
                        }
                    }
                }
            }

            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val pshape = RoundedCornerShape(18.dp)
                    Row(
                        Modifier.focusRequester(playFocus).weight(1f).height(54.dp).padFocusRing(pshape).clip(pshape)
                            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF4F86E0).copy(alpha = 0.55f), androidx.compose.ui.graphics.Color(0xFF2F5CB0).copy(alpha = 0.40f))))
                            .clickable { com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT); viewModel.launch(game) },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.Icon(painterResource(R.drawable.ic_nx_play), null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(str("action.play").uppercase(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 4.sp, color = androidx.compose.ui.graphics.Color.White)
                    }
                }
                if (hasSaves) {
                    NexusSecondaryButton(str("nexus.home.fromSave"), Modifier.fillMaxWidth(), icon = R.drawable.ic_nx_save) {
                        UiNavigator.openFrom(AppRoute.SaveManager(focusSerial = game.serial))
                    }
                }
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

                // The game's own PS2 icon (save, disc, or the downloaded set), turning.
                val serial = game.serial?.takeIf { it.isNotBlank() }
                var iconShown by remember(serial) { androidx.compose.runtime.mutableStateOf(false) }
                val pshape2 = RoundedCornerShape(18.dp)
                Row(
                    Modifier.fillMaxWidth().clip(pshape2)
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF3C6EC8).copy(alpha = 0.20f), androidx.compose.ui.graphics.Color(0xFF285096).copy(alpha = 0.06f))))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(84.dp).background(
                            androidx.compose.ui.graphics.Brush.radialGradient(listOf(androidx.compose.ui.graphics.Color(0x4078AAFF), androidx.compose.ui.graphics.Color.Transparent)),
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (serial != null) {
                            com.armsx2.ui.home.AnimatedPs2Icon(
                                key = "detail:${serial.uppercase()}",
                                load = {
                                    withContext(Dispatchers.IO) {
                                        var icon = com.armsx2.memcard.MemcardCovers.loadIcon(serial)
                                        var tries = 0
                                        while (icon == null && tries < 20) {
                                            kotlinx.coroutines.delay(200)
                                            icon = com.armsx2.memcard.MemcardCovers.loadIcon(serial)
                                            tries++
                                        }
                                        icon
                                    }
                                },
                                options = com.armsx2.memcard.Ps2IconRenderer.Options(background = false, fill = 0.9f),
                                aspect = 1f,
                                maxWidth = 200,
                                modifier = Modifier.fillMaxSize(),
                                onFirstFrame = { iconShown = true },
                            )
                        }
                        if (!iconShown) {
                            androidx.compose.material3.Icon(painterResource(R.drawable.ic_nx_card), null, tint = colors.onSurfaceVariant, modifier = Modifier.size(30.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(str("nexus.game.icon").uppercase(), fontSize = 11.sp, letterSpacing = 3.sp, color = labelBlue)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            str(if (iconShown) "nexus.game.icon.original" else "nexus.icons.generic"),
                            fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.onSurface,
                        )
                    }
                }

                // History: a ring for this game's share of the most played one, then the last seven days.
                Text(str("nexus.game.yourHistory").uppercase(), fontSize = 11.sp, letterSpacing = 4.sp, color = labelBlue)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val target = if (maxSecs > 0) (secs.toFloat() / maxSecs).coerceIn(0f, 1f) else 0f
                    val ringAnim = remember { androidx.compose.animation.core.Animatable(0f) }
                    androidx.compose.runtime.LaunchedEffect(target) {
                        ringAnim.animateTo(target, androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                    }
                    val frac = ringAnim.value
                    Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 9.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                            drawArc(androidx.compose.ui.graphics.Color(0x268CC0FF), -90f, 360f, false, style = stroke)
                            drawArc(androidx.compose.ui.graphics.Color(0xFF8CC0FF), -90f, 360f * frac, false, style = stroke)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(PlayTime.formatPlayed(secs).ifEmpty { "0m" }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            Text(str("nexus.game.played").uppercase(), fontSize = 9.sp, letterSpacing = 1.sp, color = colors.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val last = PlayTime.formatLastPlayed(PlayTime.lastPlayedMillis(game.serial))
                        Text(str("nexus.game.lastPlayed") + ": " + last.ifEmpty { str("nexus.game.never") }, fontSize = 13.sp, color = colors.onSurface)
                        Text(str("nexus.game.ringHint"), fontSize = 11.sp, lineHeight = 14.sp, color = colors.onSurfaceVariant)
                    }
                }
                val peak = (week.maxOrNull() ?: 0L).coerceAtLeast(1L)
                val grow = remember { androidx.compose.animation.core.Animatable(0f) }
                androidx.compose.runtime.LaunchedEffect(game.serial) {
                    grow.animateTo(1f, androidx.compose.animation.core.tween(850, delayMillis = 150, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                }
                val dayNames = remember {
                    val fmt = java.text.SimpleDateFormat("EEEEE", java.util.Locale.getDefault())
                    (6 downTo 0).map { back ->
                        fmt.format(java.util.Date(System.currentTimeMillis() - back * 24L * 60 * 60 * 1000)).uppercase()
                    }
                }
                Row(
                    Modifier.fillMaxWidth().height(84.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    week.forEachIndexed { i, v ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            val h = (60f * v / peak * grow.value).coerceAtLeast(if (v > 0) 4f else 0f)
                            Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.BottomCenter) {
                                // Empty days: a faint dot on the baseline, so the week still reads.
                                if (v <= 0) Box(Modifier.size(5.dp).clip(RoundedCornerShape(50)).background(androidx.compose.ui.graphics.Color(0x338CC0FF)))
                                else Box(
                                    Modifier.fillMaxWidth(0.62f).height(h.dp)
                                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                        .background(
                                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                                if (i == 6) listOf(androidx.compose.ui.graphics.Color(0xFFB4D6FF), androidx.compose.ui.graphics.Color(0xFF5B92E8))
                                                else listOf(androidx.compose.ui.graphics.Color(0xB38CC0FF), androidx.compose.ui.graphics.Color(0x408CC0FF)),
                                            ),
                                        ),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(dayNames[i], fontSize = 10.sp, color = if (i == 6) colors.onSurface else colors.onSurfaceVariant)
                        }
                    }
                }
                Text(str("nexus.game.week"), fontSize = 10.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 0.dp))

                // Achievements: the real badges when the RA web API answers; else the recorded count.
                Text(str("nexus.game.achievements").uppercase(), fontSize = 11.sp, letterSpacing = 4.sp, color = labelBlue)
                val list = badges
                when {
                    unsupported -> Text(str("nexus.game.noAchShort"), fontSize = 13.sp, color = colors.onSurfaceVariant)
                    !list.isNullOrEmpty() -> {
                        val shown = list.take(15)
                        shown.chunked(5).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { bdg ->
                                    coil.compose.AsyncImage(
                                        bdg.imageUrl, bdg.title,
                                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                                            .graphicsLayer { alpha = if (bdg.unlocked) 1f else 0.45f },
                                    )
                                }
                                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        Text(
                            str("nexus.game.badgesN").replace("{n}", list.count { it.unlocked }.toString()).replace("{t}", list.size.toString()),
                            fontSize = 11.sp, color = colors.onSurfaceVariant,
                        )
                    }
                    ach != null -> Text(
                        str("nexus.game.achievements.value").replace("{n}", ach.softcore.toString()).replace("{total}", ach.total.toString()),
                        fontSize = 14.sp, color = colors.onSurface,
                    )
                    else -> Text(str("nexus.game.noAchShort"), fontSize = 13.sp, color = colors.onSurfaceVariant)
                }

                // The BIOS this game boots with (its own, else the global one) and whether its region
                // matches the game's. Read from the BIOS image itself, as the BIOS screen does.
                val biosPick by produceState<Triple<String, Boolean, com.armsx2.BiosInfo>?>(null, game.uri) {
                    value = withContext(Dispatchers.IO) {
                        runCatching {
                            val own = game.settingsKey?.let { com.armsx2.config.ConfigStore.resolveForGame(it).system.biosFilename }?.takeIf { it.isNotBlank() }
                            val file = own?.let { java.io.File(com.armsx2.runtime.MainActivityRuntime.internalBiosDir(context), it) }?.takeIf { it.isFile }
                                ?: com.armsx2.runtime.MainActivityRuntime.bios.value?.let { java.io.File(it) }?.takeIf { it.isFile }
                                ?: return@runCatching null
                            val ownUsed = own != null && file.name == own
                            val fd = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                            kr.co.iefriends.pcsx2.NativeApp.getBiosInfoFromFd(fd.detachFd())?.let { Triple(file.nameWithoutExtension, ownUsed, it) }
                        }.getOrNull()
                    }
                }
                biosPick?.let { (biosName, ownBios, bi) ->
                    val biosRegion = when (bi.region) { 0 -> "Japan"; 1 -> "USA"; 2 -> "Europe"; 4 -> "Asia"; 6 -> "China"; else -> null }
                    val gameRegion = game.region
                    val mismatch = biosRegion != null && gameRegion != null && biosRegion != gameRegion &&
                        !(biosRegion == "Asia" && gameRegion in setOf("Hong Kong", "Korea", "Asia"))
                    val gameLabel = gameRegion?.let { r -> val k = "nexus.region." + r.replace(" ", ""); str(k).let { if (it == k) r else it } } ?: ""
                    val bshape = RoundedCornerShape(16.dp)
                    Row(
                        Modifier.fillMaxWidth().clip(bshape)
                            .background(if (mismatch) androidx.compose.ui.graphics.Color(0xFFFFB86B).copy(alpha = 0.10f) else androidx.compose.ui.graphics.Color(0xFF3C6EC8).copy(alpha = 0.12f))
                            .clickable { UiNavigator.openFrom(AppRoute.BiosManager(game)) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(Modifier.weight(1f)) {
                        // The BIOS selected right now: its file name, version, and whether it is this
                        // game's own or the app default.
                        Text("BIOS", fontSize = 11.sp, letterSpacing = 3.sp, color = androidx.compose.ui.graphics.Color(0xFF8FB6F0))
                        Spacer(Modifier.height(3.dp))
                        Text(biosName, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.onSurface, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(
                            bi.versionString + " · " + str(if (ownBios) "nexus.game.biosOwn" else "nexus.game.biosGlobal"),
                            fontSize = 12.sp, color = colors.onSurfaceVariant,
                        )
                        if (mismatch) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                str("nexus.game.biosMismatch").replace("{game}", gameLabel),
                                fontSize = 12.sp, lineHeight = 16.sp, color = androidx.compose.ui.graphics.Color(0xFFFFD29A),
                            )
                        }
                      }
                      Text("›", fontSize = 20.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
                    }
                }

                // Technical facts as quiet tags.
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    serial?.let { Ps2Tag(it, colors.onSurfaceVariant, quiet = true) }
                    if (game.extension.isNotBlank()) Ps2Tag(game.extension, colors.onSurfaceVariant, quiet = true)
                    size?.let { Ps2Tag(formatSize(it), colors.onSurfaceVariant, quiet = true) }
                    if (copies > 1) Ps2Tag(str("nexus.game.copies") + ": $copies", colors.onSurfaceVariant, quiet = true)
                }
            }
        }
    }
}

@Composable
private fun Ps2Tag(text: String, color: androidx.compose.ui.graphics.Color, quiet: Boolean = false) {
    val shape = RoundedCornerShape(50)
    Text(
        text,
        modifier = Modifier.clip(shape)
            .background(if (quiet) androidx.compose.ui.graphics.Color(0x0FFFFFFF) else color.copy(alpha = 0.14f))
            .padding(horizontal = 11.dp, vertical = 5.dp),
        fontSize = 11.sp,
        color = color,
        maxLines = 1,
    )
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
