package com.armsx2.ui.saves

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.armsx2.EnglishTitles
import com.armsx2.PlayTime
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.UiNavigator
import com.armsx2.ui.common.rememberInitialFocusRequester
import com.armsx2.ui.home.HomeViewModel
import com.armsx2.ui.nexus.NexusDivider
import com.armsx2.ui.nexus.NexusRow
import com.armsx2.ui.nexus.NexusSectionHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Nexus2 "Saves" section. Two things that are easy to confuse, kept apart:
 *  - Save states: snapshots the emulator takes (any moment, per slot), managed by SaveManager.
 *  - Memory cards: the PS2's own cards the game saves to, managed by MemoryCardScreen.
 * Both managers are the existing screens; this page lists the newest states from the real save
 * folders and opens the managers. Nothing here creates or deletes files by itself.
 */
@Composable
fun SavesScreen(homeViewModel: HomeViewModel = viewModel()) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val forceEn = EnglishTitles.enabled.value
    val entries by produceState<List<SaveEntry>?>(initialValue = null, Unit) {
        value = withContext(Dispatchers.IO) {
            runCatching { SaveCatalog.scan(context).filter { !it.isBackup }.sortedByDescending { it.modified } }.getOrDefault(emptyList())
        }
    }
    val games = homeViewModel.state.value.allGames
    val firstFocus = rememberInitialFocusRequester()

    Box(Modifier.fillMaxSize().background(com.armsx2.ui.nexus.Ps2NightBrush).windowInsetsPadding(WindowInsets.statusBars), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().widthIn(max = 840.dp).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                str("nexus.saves.title"),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp),
            )
            Text(
                str("nexus.saves.subtitle"),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
            )

            // Nexus2 "PS2 clássico": the memory cards' saves as their 3D icons, like the console's browser.
            MemcardIconGrid(games.mapNotNull { g -> g.serial?.uppercase()?.let { it to g.displayTitle(forceEn) } }.toMap())

            NexusSectionHeader(str("nexus.saves.states"))
            val list = entries
            val gameCount = list?.map { it.serial }?.distinct()?.size ?: 0
            NexusRow(
                str("nexus.saves.manageStates"),
                Modifier.focusRequester(firstFocus),
                description = when {
                    list == null -> str("nexus.saves.loading")
                    list.isEmpty() -> str("nexus.saves.statesEmpty")
                    else -> str("nexus.saves.statesCount").replace("{n}", list.size.toString()).replace("{games}", gameCount.toString())
                },
                icon = R.drawable.ic_nx_save,
                chevron = true,
                onClick = { UiNavigator.openFrom(AppRoute.SaveManager()) },
            )
            list?.take(8)?.forEach { entry ->
                NexusDivider()
                val title = games.firstOrNull { it.serial.equals(entry.serial, ignoreCase = true) }?.displayTitle(forceEn) ?: entry.serial
                val slot = when (entry.id.kind) {
                    SaveKind.Autosave -> str("nexus.saves.autosave")
                    SaveKind.Slot -> str("nexus.saves.slot").replace("{n}", (entry.id.slot ?: 0).toString())
                }
                NexusRow(
                    title,
                    description = slot,
                    value = PlayTime.formatLastPlayed(entry.modified),
                    onClick = { UiNavigator.openFrom(AppRoute.SaveManager(focusSerial = entry.serial)) },
                )
            }

            NexusSectionHeader(str("nexus.saves.cards"))
            NexusRow(
                str("nexus.saves.manageCards"),
                description = str("nexus.saves.cardsDesc"),
                icon = R.drawable.ic_nx_card,
                chevron = true,
                onClick = { UiNavigator.openFrom(AppRoute.MemoryCardManager()) },
            )
            NexusDivider()
            NexusRow(
                str("nexus.saves.backup"),
                description = str("nexus.saves.backupDesc"),
                icon = R.drawable.ic_nx_folder,
                chevron = true,
                onClick = { UiNavigator.openFrom(AppRoute.Settings(com.armsx2.navigation.SettingsCategory.General)) },
            )
        }
    }
}

/** The saves on the memory cards as turning PS2 icons, three per row; a tap opens the card manager. */
@Composable
private fun MemcardIconGrid(titles: Map<String, String>) {
    val context = LocalContext.current
    val icons by produceState<List<com.armsx2.memcard.MemcardCovers.ShowIcon>?>(null, titles.size) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                com.armsx2.memcard.MemcardCovers.viewerIcons(context, titles)
                    .filter { it.origin is com.armsx2.memcard.MemcardCovers.FromCard }
            }.getOrDefault(emptyList())
        }
    }
    val list = icons ?: return
    if (list.isEmpty()) return
    NexusSectionHeader(str("nexus.saves.memcardIcons"))
    val edge = androidx.compose.ui.graphics.Color(0xFF96C3FF).copy(alpha = 0.3f)
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
        list.take(12).chunked(3).forEach { row ->
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                row.forEach { ic ->
                    val shape = androidx.compose.foundation.shape.RoundedCornerShape(5.dp)
                    Column(
                        Modifier.weight(1f).clip(shape).clickable { UiNavigator.openFrom(AppRoute.MemoryCardManager()) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1f).clip(shape)
                                .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(androidx.compose.ui.graphics.Color(0x3D8CBEFF), androidx.compose.ui.graphics.Color(0x1A14285A))))
                                .border(1.dp, edge, shape),
                        ) {
                            com.armsx2.ui.home.AnimatedPs2Icon(
                                key = "saves:" + ic.key,
                                load = { withContext(Dispatchers.IO) { ic.load() } },
                                options = com.armsx2.memcard.Ps2IconRenderer.Options(background = false, fill = 0.85f),
                                aspect = 1f,
                                maxWidth = 200,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            ic.title, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
