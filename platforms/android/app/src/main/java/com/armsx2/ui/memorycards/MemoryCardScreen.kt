package com.armsx2.ui.memorycards

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.drawscope.translate
import com.armsx2.ui.nexus.drawRealCard
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.font.FontWeight
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.armsx2.GameInfo
import com.armsx2.i18n.str
import com.armsx2.ui.common.ArmsBackdrop
import com.armsx2.ui.common.ArmsTopBar
import com.armsx2.ui.common.EmptyState
import com.armsx2.ui.common.RoundAction
import com.armsx2.ui.common.StatusChip
import com.armsx2.ui.settings.controllerFocusable
import com.armsx2.ui.theme.Success
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MemoryCardScreen(onBack: () -> Unit, game: GameInfo? = null, viewModel: MemoryCardViewModel = viewModel()) {
    val state = viewModel.state.value
    val serial = game?.serial?.takeIf { it.isNotBlank() }
    var createDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<MemoryCardItem?>(null) }
    var backupsTarget by remember { mutableStateOf<MemoryCardItem?>(null) }
    var restoreTarget by remember {
        mutableStateOf<Pair<MemoryCardItem, com.armsx2.MemoryCardBackup.Snapshot>?>(null)
    }
    // Bumped after a snapshot or a restore so the open list re-reads from disk.
    var backupsRevision by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::import) }
    // Folder memory cards are directories, which OpenDocument() cannot return — without
    // this there was no way to import one at all, and zipping it produced a "card.zip.ps2"
    // that read as unformatted.
    val folderImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let(viewModel::importFolder) }
    // Export a (file) card out to a user-chosen location — backup, or move to another device.
    var exportPending by remember { mutableStateOf<MemoryCardItem?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val src = exportPending; exportPending = null
        if (uri != null && src != null) viewModel.export(src.file, uri)
    }
    LaunchedEffect(Unit) { viewModel.refresh() }

    // Which slot's card the screen shows the saves of (owner's design: the drawer is the selector).
    var selSlot by remember { mutableIntStateOf(0) }
    // Owner's flow (12/12): the screen opens inside the PS2 (3D front, camera flying in); picking a
    // card opens its saves; back returns to the PS2, and back again to where you came from.
    val has3D = com.armsx2.ui.nexus.MemoryCard3DAvailable
    var picked by remember { mutableStateOf(!has3D) }
    androidx.activity.compose.BackHandler(enabled = has3D && picked) { picked = false }
    var menuOpen by remember { mutableStateOf(false) }
    var cardsOpen by remember { mutableStateOf(false) }
    // Bumped after a save is deleted, so the card is read again.
    var savesRevision by remember { mutableIntStateOf(0) }
    // With a game in context the slots are that game's (per-game cards), as the slot buttons were.
    val slotCard: (Int) -> MemoryCardItem? = { n ->
        if (serial != null) viewModel.perGameCard(serial, n)?.let { name -> state.cards.firstOrNull { it.file.name.equals(name, true) } }
            ?: state.cards.firstOrNull { if (n == 1) it.slot1 else it.slot2 }
        else state.cards.firstOrNull { if (n == 1) it.slot1 else it.slot2 }
    }
    val card1 = slotCard(1)
    val card2 = slotCard(2)
    val selected = if (selSlot == 0) card1 else card2

    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxSize().background(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                0f to androidx.compose.ui.graphics.Color(0xFF163A7A),
                0.40f to androidx.compose.ui.graphics.Color(0xFF0C1E44),
                1f to McNight,
            ),
        ),
    ) {
        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(androidx.compose.foundation.layout.WindowInsets.statusBars)
                .padding(horizontal = 16.dp),
        ) {
            // Back and the title on one line (owner's layout), the tools behind "⋯".
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundAction("←", str("action.back"), { if (has3D && picked) picked = false else onBack() })
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("NEXUS2", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold, color = McBlue)
                    Text(if (has3D && picked) str("memcard.cardN").format(selSlot + 1) else str("memcard.title"),
                        fontSize = 26.sp, fontWeight = FontWeight.Light, color = McInk, maxLines = 1)
                }
                RoundAction("⋯", str("games.toolbar.more"), { menuOpen = true })
            }
            Spacer(Modifier.height(14.dp))
            if (!picked) {
                // Inside the PS2: tap a card to open it.
                // The panel's data, read from the real cards: space, saves, the last game saved (with its
                // cover from the library).
                val f1 = card1?.file; val f2 = card2?.file
                val stage by androidx.compose.runtime.produceState<Pair<List<com.armsx2.ui.nexus.StageCardInfo?>, com.armsx2.ui.nexus.StageTotals?>>(
                    listOf<com.armsx2.ui.nexus.StageCardInfo?>(null, null) to null, f1?.absolutePath, f2?.absolutePath, savesRevision,
                ) {
                    value = withContext(Dispatchers.IO) {
                        val lib: Map<String, com.armsx2.GameInfo> = runCatching {
                            val ctx = com.armsx2.runtime.MainActivityRuntime.instance?.applicationContext ?: return@runCatching emptyMap<String, com.armsx2.GameInfo>()
                            com.armsx2.data.library.GameLibraryRepository(ctx).loadCached().games.mapNotNull { g -> g.serial?.uppercase()?.let { it to g } }.toMap()
                        }.getOrDefault(emptyMap())
                        val english = com.armsx2.EnglishTitles.enabled.value
                        var free = 0L; var anySpace = false; var count = 0
                        val infos = listOf(f1, f2).mapIndexed { i, f ->
                            if (f == null) return@mapIndexed null
                            runCatching {
                                val sp = com.armsx2.memcard.Ps2MemoryCard.space(f)
                                val saves = readCardSaves(f)
                                count += saves.size
                                if (sp != null) { free += sp.freeBytes; anySpace = true }
                                val last = saves.firstOrNull()
                                val game = last?.serial?.uppercase()?.let { lib[it] }
                                com.armsx2.ui.nexus.StageCardInfo(
                                    title = com.armsx2.i18n.I18n.get("memcard.cardN").format(i + 1),
                                    freeText = sp?.let { com.armsx2.i18n.I18n.get("memcard.free").format(mb(it.freeBytes), mb(it.totalBytes)) } ?: f.name,
                                    used = sp?.let { if (it.totalBytes > 0) 1f - it.freeBytes.toFloat() / it.totalBytes else null },
                                    lastTitle = last?.let { game?.displayTitle(english)?.takeIf { t -> t.isNotBlank() } ?: it.title.replace('\n', ' ') },
                                    lastWhen = last?.modified?.takeIf { it > 0 }?.let { com.armsx2.i18n.I18n.get("memcard.stage.last").format(dateText(it)) },
                                    lastGame = game,
                                )
                            }.getOrNull()
                        }
                        infos to com.armsx2.ui.nexus.StageTotals(if (anySpace) mb(free) else "—", count)
                    }
                }
                com.armsx2.ui.nexus.Ps2FrontStage(
                    present = listOf(card1 != null, card2 != null),
                    cards = stage.first,
                    totals = stage.second,
                    onPick = { selSlot = it; picked = true },
                    modifier = Modifier.weight(1f).fillMaxWidth()
                        .controllerFocusable("memcard.stage", onConfirm = { picked = true }),
                )
            } else if (!has3D) CardPicker3D(
                cards = listOf(card1, card2),
                selected = selSlot,
                onSelect = { selSlot = it },
                modifier = Modifier.fillMaxWidth().height(170.dp)
                    .controllerFocusable("memcard.dock", onConfirm = { selSlot = 1 - selSlot }),
            )
            if (picked) {
                CardUsage(selSlot, selected, revision = savesRevision, onPick = { cardsOpen = true })
                Spacer(Modifier.height(12.dp))
                CardSaves(selected, Modifier.weight(1f).fillMaxWidth(), revision = savesRevision, onChanged = { savesRevision++ }, onPickCard = { cardsOpen = true })
            }
        }
    }

    if (menuOpen) {
        com.armsx2.ui.common.PadModal(key = "memcard-menu", onDismiss = { menuOpen = false }, initialFocusId = "memcard.menu.new") {
            McSheet {
                McMenuRow("memcard.menu.new", "＋", str("memcard.newCard").trimStart('+', ' ')) { menuOpen = false; createDialog = true }
                McMenuRow("memcard.menu.file", "⇩", str("memcard.importFile")) { menuOpen = false; importer.launch(arrayOf("application/octet-stream", "*/*")) }
                McMenuRow("memcard.menu.folder", "▣", str("memcard.importFolder")) { menuOpen = false; folderImporter.launch(null) }
                McMenuRow("memcard.menu.refresh", "↻", str("games.card.refresh")) { menuOpen = false; viewModel.refresh() }
                McMenuRow("memcard.menu.all", "☰", str("memcard.allCards")) { menuOpen = false; cardsOpen = true }
                McMenuRow("memcard.menu.backup", "⬒", str("nexus.saves.backup")) {
                    menuOpen = false
                    com.armsx2.navigation.UiNavigator.openFrom(com.armsx2.navigation.AppRoute.Settings(com.armsx2.navigation.SettingsCategory.General))
                }
            }
        }
    }
    if (cardsOpen) {
        // Every card, with everything the old list had: slot 1/2 (per game with a game in context),
        // use global, export, backups, delete.
        com.armsx2.ui.common.PadModal(key = "memcard-cards", onDismiss = { cardsOpen = false }) {
            McSheet(Modifier.heightIn(max = 560.dp)) {
                Text(str("memcard.allCards"), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = McInk,
                    modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
                if (state.cards.isEmpty()) {
                    EmptyState(str("memcard.empty"), str("memcard.size.hint"), str("memcard.create"), { cardsOpen = false; createDialog = true },
                        Modifier.fillMaxWidth().height(240.dp).controllerFocusable("memcard.empty.create", onConfirm = { cardsOpen = false; createDialog = true }))
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(state.cards, key = { it.file.absolutePath }) { item ->
                            val gameSlot1 = serial?.let { viewModel.perGameCard(it, 1) }
                            val gameSlot2 = serial?.let { viewModel.perGameCard(it, 2) }
                            MemoryCardRow(
                                item = item,
                                perGame = serial != null,
                                slot1Active = if (serial != null) gameSlot1.equals(item.file.name, true) else item.slot1,
                                slot2Active = if (serial != null) gameSlot2.equals(item.file.name, true) else item.slot2,
                                onSlot1 = { if (serial != null) viewModel.assignToGame(serial, 1, item) else viewModel.assign(1, item) },
                                onSlot2 = { if (serial != null) viewModel.assignToGame(serial, 2, item) else viewModel.assign(2, item) },
                                onClearSlot1 = serial?.let { s -> { viewModel.clearGameCard(s, 1) } },
                                onClearSlot2 = serial?.let { s -> { viewModel.clearGameCard(s, 2) } },
                                onExport = item.takeIf { !it.file.isDirectory }?.let { card -> { exportPending = card; exporter.launch(card.file.name) } },
                                onBackups = { backupsTarget = item },
                                onDelete = { deleteTarget = item },
                            )
                        }
                    }
                }
            }
        }
    }

    if (createDialog) {
        CreateCardDialog(
            onDismiss = { createDialog = false },
            onCreate = { name, type, size -> viewModel.create(name, type, size); createDialog = false },
        )
    }
    deleteTarget?.let { item ->
        com.armsx2.ui.common.ConfirmOverlay(
            title = str("memcard.delete.confirm"),
            message = str("memcard.delete.body").format(item.file.name),
            confirmLabel = str("action.delete"),
            destructive = true,
            idPrefix = "memcard-delete",
            onConfirm = { viewModel.delete(item); deleteTarget = null },
            onDismiss = { deleteTarget = null },
        )
    }
    backupsTarget?.let { item ->
        // Re-read on every revision bump so a snapshot or restore taken from inside this panel is
        // reflected without closing it.
        val snapshots = remember(item.file.absolutePath, backupsRevision) { viewModel.backups(item.file) }
        com.armsx2.ui.common.PadModal(
            key = "memcard-backups",
            onDismiss = { backupsTarget = null },
            initialFocusId = "memcard.backups.close",
        ) {
            Surface(
                modifier = Modifier.padding(24.dp).widthIn(max = 460.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        str("memcard.backups.title").format(item.file.name),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (snapshots.isEmpty()) {
                        Text(
                            str("memcard.backups.empty"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        LazyColumn(
                            Modifier.heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(snapshots, key = { it.file.absolutePath }) { snap ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(snap.takenAtText, style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            listOfNotNull(humanSize(snap.sizeBytes), snap.game)
                                                .joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (snap.healthy) {
                                        StatusChip(str("memcard.backups.good"), Success)
                                    } else {
                                        // Kept and shown rather than hidden: the pre-restore copy
                                        // of a broken card is exactly what someone may need back.
                                        Text(
                                            str("memcard.backups.suspect"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    val restore = { restoreTarget = item to snap }
                                    TextButton(
                                        onClick = restore,
                                        modifier = Modifier.controllerFocusable(
                                            "memcard.backups.${snap.file.name}", onConfirm = restore),
                                    ) { Text(str("memcard.backups.restore")) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    // The switch lives here rather than in a settings tab because this panel is
                    // where someone goes when they are thinking about backups at all.
                    var autoBackups by remember { mutableStateOf(com.armsx2.MemoryCardBackup.isEnabled()) }
                    com.armsx2.ui.common.SettingSwitchRow(
                        title = str("memcard.backups.auto"),
                        description = str("memcard.backups.auto.help"),
                        checked = autoBackups,
                        onCheckedChange = { autoBackups = it; com.armsx2.MemoryCardBackup.setEnabled(it) },
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        val backupNow = {
                            scope.launch {
                                withContext(Dispatchers.IO) { viewModel.backupNow(item.file) }
                                backupsRevision++
                            }
                            Unit
                        }
                        TextButton(
                            onClick = backupNow,
                            modifier = Modifier.controllerFocusable("memcard.backups.now", onConfirm = backupNow),
                        ) { Text(str("memcard.backups.now")) }
                        Spacer(Modifier.width(8.dp))
                        val close = { backupsTarget = null }
                        TextButton(
                            onClick = close,
                            modifier = Modifier.controllerFocusable("memcard.backups.close", onConfirm = close),
                        ) { Text(str("action.ok")) }
                    }
                }
            }
        }
    }
    restoreTarget?.let { (item, snap) ->
        com.armsx2.ui.common.ConfirmOverlay(
            title = str("memcard.backups.restore.confirm"),
            message = str("memcard.backups.restore.body").format(item.file.name, snap.takenAtText),
            confirmLabel = str("memcard.backups.restore"),
            destructive = true,
            idPrefix = "memcard-restore",
            onConfirm = {
                restoreTarget = null
                scope.launch {
                    withContext(Dispatchers.IO) { viewModel.restoreBackup(snap) }
                    backupsRevision++
                }
            },
            onDismiss = { restoreTarget = null },
        )
    }
    (state.error ?: state.message)?.let { message ->
        com.armsx2.ui.common.NotifyOverlay(
            title = if (state.error != null) str("memcard.title") else str("action.ok"),
            message = message,
            onDismiss = viewModel::dismissMessage,
            idPrefix = "memcard.message",
        )
    }
}

@Composable
private fun MemoryCardRow(
    item: MemoryCardItem,
    perGame: Boolean,
    slot1Active: Boolean,
    slot2Active: Boolean,
    onSlot1: () -> Unit,
    onSlot2: () -> Unit,
    onClearSlot1: (() -> Unit)?,
    onClearSlot2: (() -> Unit)?,
    onExport: (() -> Unit)?,
    onBackups: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(19.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
    ) {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (item.file.isDirectory) "🗀" else "▤", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.file.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (item.file.isDirectory) "Folder" else humanSize(item.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The slot buttons ARE the per-game control when a game is in context, so the
                // old slot-1-only "This game" button is gone. "Use global" undoes a per-game
                // pick — previously there was no way to undo one at all.
                if (slot1Active) StatusChip(str("memcard.slot1.active"), Success) else OutlinedButton(onClick = onSlot1, modifier = Modifier.controllerFocusable("memcard.${item.file.name}.slot1", onConfirm = onSlot1)) { Text(str("memcard.slot1")) }
                if (perGame && slot1Active && onClearSlot1 != null) {
                    Spacer(Modifier.width(7.dp))
                    TextButton(onClick = onClearSlot1, modifier = Modifier.controllerFocusable("memcard.${item.file.name}.slot1.global", onConfirm = onClearSlot1)) { Text(str("memcard.useGlobal")) }
                }
                Spacer(Modifier.width(7.dp))
                if (slot2Active) StatusChip(str("memcard.slot2.active"), Success) else OutlinedButton(onClick = onSlot2, modifier = Modifier.controllerFocusable("memcard.${item.file.name}.slot2", onConfirm = onSlot2)) { Text(str("memcard.slot2")) }
                if (perGame && slot2Active && onClearSlot2 != null) {
                    Spacer(Modifier.width(7.dp))
                    TextButton(onClick = onClearSlot2, modifier = Modifier.controllerFocusable("memcard.${item.file.name}.slot2.global", onConfirm = onClearSlot2)) { Text(str("memcard.useGlobal")) }
                }
                if (onExport != null) {
                    Spacer(Modifier.width(7.dp))
                    TextButton(onClick = onExport, modifier = Modifier.controllerFocusable("memcard.${item.file.name}.export", onConfirm = onExport)) { Text(str("action.export")) }
                }
                Spacer(Modifier.width(7.dp))
                TextButton(onClick = onBackups, modifier = Modifier.controllerFocusable("memcard.${item.file.name}.backups", onConfirm = onBackups)) { Text(str("memcard.backups")) }
                TextButton(onClick = onDelete, enabled = !item.slot1 && !item.slot2, modifier = Modifier.controllerFocusable("memcard.${item.file.name}.delete", onConfirm = onDelete)) { Text(str("action.delete")) }
            }
        }
    }
}

@Composable
private fun CreateCardDialog(onDismiss: () -> Unit, onCreate: (String, Int, Int) -> Unit) {
    var name by remember { mutableStateOf("MemoryCard") }
    var size by remember { mutableIntStateOf(1) }
    var type by remember { mutableIntStateOf(1) } // 1 = File, 2 = Folder
    val nameLabel = str("memcard.cardName.label")
    // Live update, not "closing the keyboard is the done signal": this panel outlives the
    // keyboard, so the draft name has to be visible on the row behind it while you type.
    val editName = { com.armsx2.ui.home.LibraryKeyboard.open(name, { name = it }, nameLabel) }
    com.armsx2.ui.common.PadModal(
        key = "memcard-create",
        onDismiss = onDismiss,
        initialFocusId = "memcard.create.name",
    ) {
      Surface(
        modifier = Modifier
            .padding(24.dp)
            .widthIn(max = 420.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        tonalElevation = 6.dp,
      ) {
        Column(Modifier.padding(20.dp)) {
                Text(
                    str("memcard.newCard.title"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = editName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .controllerFocusable("memcard.create.name", RoundedCornerShape(12.dp), onConfirm = editName),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(nameLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(str("memcard.type.label"))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(1 to str("memcard.type.file"), 2 to str("memcard.type.folder")).forEach { (id, label) ->
                        Surface(onClick = { type = id }, modifier = Modifier.controllerFocusable("memcard.create.type$id", RoundedCornerShape(10.dp), onConfirm = { type = id }), shape = RoundedCornerShape(10.dp), color = if (type == id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                            Text(label, Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                        }
                    }
                }
                if (type == 1) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf(1 to "8 MB", 2 to "16 MB", 3 to "32 MB", 4 to "64 MB").forEach { (id, label) ->
                            Surface(onClick = { size = id }, modifier = Modifier.controllerFocusable("memcard.create.size$id", RoundedCornerShape(10.dp), onConfirm = { size = id }), shape = RoundedCornerShape(10.dp), color = if (size == id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                                Text(label, Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.controllerFocusable("memcard.create.cancel", onConfirm = onDismiss)) { Text(str("action.cancel")) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { onCreate(name, type, size) }, modifier = Modifier.controllerFocusable("memcard.create", onConfirm = { onCreate(name, type, size) })) { Text(str("memcard.create")) }
                }
        }
      }
    }
}

private fun humanSize(bytes: Long): String = if (bytes >= 1024L * 1024L) "%.1f MB".format(bytes / (1024f * 1024f)) else "${bytes / 1024L} KB"

private val McNight = androidx.compose.ui.graphics.Color(0xFF050B1C)
private val McBlue = androidx.compose.ui.graphics.Color(0xFF8CC0FF)
private val McInk = androidx.compose.ui.graphics.Color(0xFFEAF2FF)
private val McInk2 = androidx.compose.ui.graphics.Color(0xFFA9BBDA)

@Composable
private fun McSheet(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.padding(20.dp).widthIn(max = 480.dp)
            .clip(shape)
            .background(androidx.compose.ui.graphics.Color(0xF20C1730))
            .border(1.dp, McBlue.copy(alpha = 0.27f), shape)
            .padding(12.dp),
        content = content,
    )
}

@Composable
private fun McMenuRow(id: String, glyph: String, label: String, onClick: () -> Unit) {
    Row(
        Modifier.widthIn(min = 220.dp).clip(RoundedCornerShape(12.dp))
            .controllerFocusable(id, RoundedCornerShape(12.dp), onConfirm = onClick)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(glyph, color = McBlue, fontSize = 15.sp, modifier = Modifier.width(24.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = McInk, fontSize = 15.sp)
    }
}

/** What a save on the card looks like when read: fine, without its icon, or damaged/incompatible. */
private enum class SaveStatus { OK, NO_ICON, DAMAGED }

/** One save inside a card, as the card's own directory lists it. */
private class CardSave(
    val folder: String,
    val title: String,
    val serial: String?,
    val modified: Long,
    val size: Long,
    val status: SaveStatus,
)

/** Reads every save on [file] (nothing else: no save states, no other card). */
private fun readCardSaves(file: java.io.File): List<CardSave> =
    com.armsx2.memcard.Ps2MemoryCard.open(file)?.use { c ->
        c.saves().map { save ->
            val sysBytes = save.read("icon.sys")
            val sys = sysBytes?.let { com.armsx2.memcard.Ps2IconSys.parse(it) }
            val status = when {
                sysBytes == null -> SaveStatus.NO_ICON
                sys == null || save.read(sys.iconNormal) == null -> SaveStatus.DAMAGED
                else -> SaveStatus.OK
            }
            CardSave(save.folder, sys?.title?.takeIf { it.isNotBlank() } ?: save.folder, save.serial, save.modifiedMillis, save.sizeBytes, status)
        }.sortedByDescending { it.modified }
    }.orEmpty()

private fun vmRunning(): Boolean =
    com.armsx2.runtime.MainActivityRuntime.nativeReady.value &&
        com.armsx2.runtime.MainActivityRuntime.eState.value != com.armsx2.EmuState.STOPPED

/**
 * What is on the selected card, and only on it (owner, 12/12): two tabs. Saves lists every save the
 * card holds (also those without an icon, marked), with its icon, title, game code, size and date,
 * and can delete one. Ícones shows the original icons of that card alone. The emulator's save
 * states are not card data, so they are only reached from the link at the bottom.
 */
@Composable
private fun CardSaves(card: MemoryCardItem?, modifier: Modifier, revision: Int, onChanged: () -> Unit, onPickCard: () -> Unit) {
    val file = card?.file
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val saves by androidx.compose.runtime.produceState<List<CardSave>?>(null, file?.absolutePath, file?.lastModified(), revision) {
        value = null
        value = if (file == null) emptyList() else withContext(Dispatchers.IO) { runCatching { readCardSaves(file) }.getOrDefault(emptyList()) }
    }
    var open by remember { mutableStateOf<CardSave?>(null) }
    var toDelete by remember { mutableStateOf<CardSave?>(null) }
    var busy by remember { mutableStateOf(false) }
    open?.let { sv -> if (file != null) SaveIconModal(file, sv, onDelete = { open = null; toDelete = sv }) { open = null } }
    toDelete?.let { sv ->
        com.armsx2.ui.common.ConfirmOverlay(
            title = str("memcard.save.delete.title"),
            message = str("memcard.save.delete.body").format(sv.title.replace('\n', ' '), file?.name.orEmpty()),
            confirmLabel = str("action.delete"),
            destructive = true,
            idPrefix = "memcard-save-delete",
            onDismiss = { toDelete = null },
            onConfirm = {
                toDelete = null
                val target = file ?: return@ConfirmOverlay
                if (vmRunning()) {
                    android.widget.Toast.makeText(context, com.armsx2.i18n.I18n.get("memcard.save.delete.running"), android.widget.Toast.LENGTH_LONG).show()
                    return@ConfirmOverlay
                }
                busy = true
                scope.launch {
                    // A copy of this card goes to the backups first (owner's choice); if the delete
                    // does not check out, that copy is put back.
                    val msg = withContext(Dispatchers.IO) {
                        val snap = runCatching {
                            com.armsx2.MemoryCardBackup.snapshot(context, target, com.armsx2.MemoryCardBackup.Reason.MANUAL, game = null)
                        }.getOrNull() ?: return@withContext com.armsx2.i18n.I18n.get("memcard.save.delete.noBackup")
                        if (com.armsx2.memcard.Ps2MemoryCard.deleteSave(target, sv.folder)) com.armsx2.i18n.I18n.get("memcard.save.deleted")
                        else {
                            runCatching { com.armsx2.MemoryCardBackup.restore(context, snap) }
                            com.armsx2.i18n.I18n.get("memcard.save.delete.failed")
                        }
                    }
                    busy = false
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                    onChanged()
                }
            },
        )
    }
    Column(modifier) {
        var tab by remember { mutableIntStateOf(0) }
        McTabs(tab) { tab = it }
        Spacer(Modifier.height(12.dp))
        val list = saves
        androidx.compose.foundation.layout.Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                file == null -> McEmpty(str("memcard.emptySlot.body"), str("memcard.allCards"), onPickCard)
                list == null || busy -> McEmpty(str("memcard.viewer.loading"), null, null)
                // Owner's layout (11/12, confirmed 12/12): Saves = the save states, with their pictures;
                // Ícones = the saves on this card, as their icons (tap one for its details and delete).
                tab == 0 -> StatesTab(file, list) { open = it }
                else -> {
                    val icons = list
                    if (icons.isEmpty()) IconsEmpty(0)
                    else androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(icons.size, key = { "icon:" + icons[it].folder }) { i ->
                            val sv = icons[i]
                            if (sv.status == SaveStatus.OK) IconTile(file, sv) { open = sv } else PlainIconTile(sv) { open = sv }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The Saves tab: the emulator's save states, big, with the game's picture — first those made with
 * this card in the slot, then the others.
 */
@Composable
private fun StatesTab(file: java.io.File, saves: List<CardSave>, onOpen: (CardSave) -> Unit) {
    // The library, to show each card save as its game (cover and name) — design review, 12/12.
    val library by androidx.compose.runtime.produceState<Map<String, com.armsx2.GameInfo>>(emptyMap()) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val ctx = com.armsx2.runtime.MainActivityRuntime.instance?.applicationContext ?: return@runCatching emptyMap()
                com.armsx2.data.library.GameLibraryRepository(ctx).loadCached().games
                    .mapNotNull { g -> g.serial?.uppercase()?.let { it to g } }.toMap()
            }.getOrDefault(emptyMap())
        }
    }
    val states by androidx.compose.runtime.produceState<Pair<List<java.io.File>, List<java.io.File>>?>(null, file.name) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val ctx = com.armsx2.runtime.MainActivityRuntime.instance?.applicationContext ?: return@runCatching emptyList<java.io.File>() to emptyList()
                val all = com.armsx2.ui.saves.SaveCatalog.scan(ctx).filter { !it.isBackup }.sortedByDescending { it.modified }.map { it.file }
                val mine = all.filter { com.armsx2.ui.saves.SaveStateCards.cardOf(it.absolutePath).equals(file.name, true) }
                mine to (all - mine.toSet())
            }.getOrDefault(emptyList<java.io.File>() to emptyList())
        }
    }
    val st = states
    if (st == null) { McEmpty(str("memcard.viewer.loading"), null, null); return }
    val manage = { com.armsx2.navigation.UiNavigator.openFrom(com.armsx2.navigation.AppRoute.SaveManager()) }
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        val span: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> androidx.compose.foundation.lazy.grid.GridItemSpan =
            { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }
        // First what is on this card, as games; then the emulator's save states, apart.
        item(key = "h-card", span = span) { McSection(str("memcard.section.onCardPlain")) }
        if (saves.isEmpty()) item(key = "card-none", span = span) {
            Text(str("memcard.noSaves"), color = McInk2, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
        }
        items(saves.size, key = { "c:" + saves[it].folder }, span = { span() }) { i ->
            val sv = saves[i]
            CardSaveRow(file, sv, sv.serial?.uppercase()?.let { library[it] }) { onOpen(sv) }
        }
        if (st.first.isNotEmpty()) {
            item(key = "h-mine", span = span) { McSection(str("memcard.states.mine")) }
            items(st.first.size, key = { "m:" + st.first[it].absolutePath }) { i -> StateTile(st.first[i], Modifier.fillMaxWidth()) }
        }
        if (st.second.isNotEmpty()) {
            item(key = "h-other", span = span) { McSection(if (st.first.isEmpty()) str("memcard.section.states") else str("memcard.states.others")) }
            items(st.second.size, key = { "o:" + st.second[it].absolutePath }) { i -> StateTile(st.second[i], Modifier.fillMaxWidth()) }
        }
        if (st.first.isEmpty() && st.second.isEmpty()) item(key = "none", span = span) {
            Text(str("nexus.saves.statesEmpty"), color = McInk2, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
        }
        item(key = "manage", span = span) {
            Text(str("nexus.saves.manageStates") + "  ›", color = McBlue, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, McBlue.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    .controllerFocusable("memcard.states.manage", RoundedCornerShape(14.dp), onConfirm = manage)
                    .clickable { manage() }.padding(horizontal = 14.dp, vertical = 12.dp))
        }
    }
}

/** One save on the card, shown as its game: the cover (or the save's icon), the game's name, date and size. */
@Composable
private fun CardSaveRow(card: java.io.File, save: CardSave, game: com.armsx2.GameInfo?, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val english = com.armsx2.EnglishTitles.enabled.value
    Row(
        Modifier.fillMaxWidth().clip(shape).background(androidx.compose.ui.graphics.Color(0xFF0C1730)).border(1.dp, McBlue.copy(alpha = 0.15f), shape)
            .controllerFocusable("memcard.cardsave.${save.folder}", shape, onConfirm = onOpen).clickable { onOpen() }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(Modifier.width(44.dp).height(60.dp).clip(RoundedCornerShape(8.dp)).background(McNight), contentAlignment = Alignment.Center) {
            when {
                game != null -> com.armsx2.ui.common.GameCoverArt(game, Modifier.fillMaxSize(), whole = true)
                save.status == SaveStatus.OK -> com.armsx2.ui.home.AnimatedPs2Icon(
                    key = "row:" + card.absolutePath + "|" + save.folder + "|" + save.modified,
                    load = { withContext(Dispatchers.IO) { com.armsx2.memcard.MemcardCovers.loadForViewer(com.armsx2.memcard.MemcardCovers.SaveRef(card, save.folder, save.title, save.serial, save.modified)) } },
                    options = com.armsx2.memcard.Ps2IconRenderer.Options(background = false), aspect = 1f, maxWidth = 96, modifier = Modifier.fillMaxSize().padding(3.dp))
                else -> Text("▢", color = McInk2, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(game?.displayTitle(english)?.takeIf { it.isNotBlank() } ?: save.title.replace('\n', ' '), color = McInk, fontSize = 14.sp,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(save.modified.takeIf { it > 0 }?.let { str("memcard.savedAt").format(dateText(it)) }, sizeText(save.size)).joinToString(" · "),
                color = McInk2, fontSize = 11.sp, maxLines = 1)
        }
    }
}

/** A save of the card without a usable icon, in the Ícones grid: a plain mark and its name. */
@Composable
private fun PlainIconTile(save: CardSave, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.aspectRatio(1f).clip(shape).background(androidx.compose.ui.graphics.Color(0xFF0C1730)).border(1.dp, McBlue.copy(alpha = 0.2f), shape)
            .controllerFocusable("memcard.icon.${save.folder}", shape, onConfirm = onOpen).clickable { onOpen() }.padding(8.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (save.status == SaveStatus.DAMAGED) "!" else "▢", fontSize = 22.sp, color = if (save.status == SaveStatus.DAMAGED) SaveBad else McInk2)
        Text(save.title.replace('\n', ' '), fontSize = 10.sp, color = McInk2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/**
 * The Saves tab (owner, 12/12: the saves as saves, not as a second icon wall): first the saves on
 * this card, one per line (small icon, title, game code, size, date, state, delete); then, apart and
 * labelled as such, the emulator's save states, which live outside the card.
 */
@Composable
private fun SavesTab(file: java.io.File, list: List<CardSave>, onOpen: (CardSave) -> Unit, onDelete: (CardSave) -> Unit) {
    val states by androidx.compose.runtime.produceState(emptyList<java.io.File>(), file.name) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val all = com.armsx2.ui.saves.SaveCatalog.scan(com.armsx2.runtime.MainActivityRuntime.instance?.applicationContext ?: return@runCatching emptyList())
                    .filter { !it.isBackup }.sortedByDescending { it.modified }.map { it.file }
                val mine = all.filter { com.armsx2.ui.saves.SaveStateCards.cardOf(it.absolutePath).equals(file.name, true) }
                mine + (all - mine.toSet())
            }.getOrDefault(emptyList())
        }
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "h-card") { McSection(str("memcard.section.onCard").format(list.size)) }
        if (list.isEmpty()) item(key = "none") { Text(str("memcard.noSaves"), color = McInk2, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp)) }
        items(list, key = { "save:" + it.folder }) { sv -> SaveRow(file, sv, { onOpen(sv) }, { onDelete(sv) }) }
        item(key = "h-states") {
            Spacer(Modifier.height(8.dp))
            McSection(str("memcard.section.states"))
            Text(str("memcard.states.linkHint"), color = McInk2, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        }
        item(key = "states") {
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(states.size, key = { states[it].absolutePath }) { i -> StateTile(states[i]) }
                item {
                    val manage = { com.armsx2.navigation.UiNavigator.openFrom(com.armsx2.navigation.AppRoute.SaveManager()) }
                    Column(
                        Modifier.width(120.dp).height(160.dp).clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, McBlue.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .controllerFocusable("memcard.states.manage", RoundedCornerShape(14.dp), onConfirm = manage)
                            .clickable { manage() }.padding(10.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("⚙", color = McBlue, fontSize = 18.sp)
                        Text(str("nexus.saves.manageStates"), color = McBlue, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            if (states.isEmpty()) Text(str("nexus.saves.statesEmpty"), color = McInk2, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
        }
    }
}

@Composable
private fun McSection(text: String) {
    Text(text.uppercase(), fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold, color = McBlue,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp))
}

/** One save of the card on one line: small icon, title, game code · size · date, its state, delete. */
@Composable
private fun SaveRow(card: java.io.File, save: CardSave, onOpen: () -> Unit, onDelete: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(androidx.compose.ui.graphics.Color(0xFF0C1730)).border(1.dp, McBlue.copy(alpha = 0.18f), shape)
            .controllerFocusable("memcard.save.${save.folder}", shape, onConfirm = onOpen).clickable { onOpen() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(McNight), contentAlignment = Alignment.Center,
        ) {
            if (save.status == SaveStatus.OK) {
                com.armsx2.ui.home.AnimatedPs2Icon(
                    key = "row:" + card.absolutePath + "|" + save.folder + "|" + save.modified,
                    load = { withContext(Dispatchers.IO) { com.armsx2.memcard.MemcardCovers.loadForViewer(com.armsx2.memcard.MemcardCovers.SaveRef(card, save.folder, save.title, save.serial, save.modified)) } },
                    options = com.armsx2.memcard.Ps2IconRenderer.Options(background = false),
                    aspect = 1f, maxWidth = 96, modifier = Modifier.fillMaxSize().padding(3.dp),
                )
            } else Text(if (save.status == SaveStatus.DAMAGED) "!" else "▢", fontSize = 18.sp, color = if (save.status == SaveStatus.DAMAGED) SaveBad else McInk2)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(save.title.replace('\n', ' '), color = McInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(save.serial ?: save.folder, sizeText(save.size), save.modified.takeIf { it > 0 }?.let { dateText(it) }).joinToString(" · "),
                color = McInk2, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            when (save.status) {
                SaveStatus.NO_ICON -> Text(str("memcard.save.noIcon"), color = SaveWarn, fontSize = 11.sp)
                SaveStatus.DAMAGED -> Text(str("memcard.save.damaged"), color = SaveBad, fontSize = 11.sp)
                SaveStatus.OK -> Unit
            }
        }
        Text("🗑", fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, McBlue.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                .controllerFocusable("memcard.save.${save.folder}.delete", RoundedCornerShape(10.dp), onConfirm = onDelete)
                .clickable { onDelete() }.padding(top = 8.dp))
    }
}

@Composable
private fun StateTile(file: java.io.File, modifier: Modifier = Modifier.width(170.dp)) {
    val serial = remember(file) { com.armsx2.ui.saves.SaveFileName.parse(file.name)?.serial }
    val openIt = { com.armsx2.navigation.UiNavigator.openFrom(com.armsx2.navigation.AppRoute.SaveManager(focusSerial = serial)) }
    val image by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, file.absolutePath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = kr.co.iefriends.pcsx2.NativeApp.getSaveStateImage(file.absolutePath) ?: return@runCatching null
                if (bytes.isEmpty()) null else android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clip(shape).background(androidx.compose.ui.graphics.Color(0xFF0C1730)).border(1.dp, McBlue.copy(alpha = 0.25f), shape)
        .controllerFocusable("memcard.state.${file.name}", shape, onConfirm = openIt).clickable { openIt() }) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(106.dp).background(McNight)) {
            image?.let {
                androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            }
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(file.name.substringBefore(" ("), color = McInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(str("memcard.savedAt").format(dateText(file.lastModified())), color = McInk2, fontSize = 11.sp, maxLines = 1)
        }
    }
}


/** The Ícones tab when the card's saves carry none: says so, and that they are still in Saves. */
@Composable
private fun IconsEmpty(saves: Int) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.Canvas(Modifier.size(54.dp)) {
            val w = size.width; val h = size.height
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(w / 2, 0f); lineTo(w, h * 0.25f); lineTo(w, h * 0.75f); lineTo(w / 2, h); lineTo(0f, h * 0.75f); lineTo(0f, h * 0.25f); close()
                moveTo(w / 2, 0f); lineTo(w / 2, h); moveTo(0f, h * 0.25f); lineTo(w / 2, h * 0.5f); lineTo(w, h * 0.25f)
            }
            drawPath(p, McBlue.copy(alpha = 0.7f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()))
        }
        Spacer(Modifier.height(10.dp))
        Text(str("memcard.icons.empty.title"), color = McInk, fontSize = 15.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(4.dp))
        Text(if (saves > 0) str("memcard.icons.empty.body").format(saves) else str("memcard.noSaves"),
            color = McInk2, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/** The card's space: which slot, its file, and how much is free (counted from the card itself). */
@Composable
private fun CardUsage(slot: Int, card: MemoryCardItem?, revision: Int, onPick: () -> Unit) {
    val file = card?.file
    val space by androidx.compose.runtime.produceState<com.armsx2.memcard.Ps2MemoryCard.Space?>(null, file?.absolutePath, file?.lastModified(), revision) {
        value = file?.let { f -> withContext(Dispatchers.IO) { com.armsx2.memcard.Ps2MemoryCard.space(f) } }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(str("memcard.slotN").format(slot + 1), color = McInk, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text("  ·  " + (file?.name ?: str("memcard.emptySlot")), color = McInk2, fontSize = 12.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).clickable { onPick() })
            val sp = space
            Text(
                when {
                    sp != null -> str("memcard.free").format(mb(sp.freeBytes), mb(sp.totalBytes))
                    file?.isDirectory == true -> com.armsx2.i18n.I18n.get("memcard.type.folder")
                    else -> ""
                },
                color = McInk2, fontSize = 12.sp,
            )
        }
        val sp = space
        androidx.compose.foundation.layout.Box(
            Modifier.padding(top = 6.dp).fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.07f)),
        ) {
            if (sp != null && sp.totalBytes > 0) {
                val used = (1f - sp.freeBytes.toFloat() / sp.totalBytes).coerceIn(0f, 1f)
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth(used).fillMaxHeight().clip(RoundedCornerShape(50)).background(McBlue))
            }
        }
    }
}

private fun mb(bytes: Long): String = "%.1f MB".format(bytes / (1024f * 1024f))

/**
 * The two memory cards as 3D objects, side by side at a soft three-quarter angle (owner's choice):
 * a tap shows that card's contents, holding lifts it; the chosen one has a thin blue line under it,
 * never a light. An empty slot shows a dashed outline.
 */
@Composable
private fun CardPicker3D(cards: List<MemoryCardItem?>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val held = remember { androidx.compose.runtime.mutableStateListOf(false, false) }
    val l0 by androidx.compose.animation.core.animateFloatAsState(if (held[0]) 1f else 0f, androidx.compose.animation.core.spring(0.55f, 260f), label = "pick0")
    val l1 by androidx.compose.animation.core.animateFloatAsState(if (held[1]) 1f else 0f, androidx.compose.animation.core.spring(0.55f, 260f), label = "pick1")
    val lifts = listOf(l0, l1)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val cardH = (maxHeight - 40.dp).coerceAtMost(130.dp)
        val centers = listOf(0.30f, 0.70f)
        val poses = with(density) {
            (0..1).map { i ->
                val present = cards.getOrNull(i) != null
                com.armsx2.ui.nexus.CardPose(
                    cx = maxWidth.toPx() * centers[i],
                    cy = (12.dp + cardH / 2).toPx() + if (present) 0f else maxHeight.toPx() * 3f,
                    height = cardH.toPx(),
                    yaw = -0.40f + lifts[i] * 0.18f,
                    pitch = 0.22f - lifts[i] * 0.12f,
                    lift = lifts[i] * 10.dp.toPx(),
                )
            }
        }
        com.armsx2.ui.nexus.MemoryCards3D(poses, Modifier.fillMaxSize()) {
            // Without 3D on this device: the drawn card, as before.
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                poses.forEachIndexed { i, p ->
                    if (cards.getOrNull(i) == null) return@forEachIndexed
                    val ch = p.height; val cw = ch * 0.70f
                    translate(left = p.cx - cw / 2, top = p.cy - ch / 2 - p.lift) {
                        drawRealCard(androidx.compose.ui.geometry.Size(cw, ch), androidx.compose.ui.geometry.Offset.Zero, null, measurer)
                    }
                }
            }
        }
        Row(Modifier.fillMaxSize()) {
            (0..1).forEach { i ->
                val present = cards.getOrNull(i) != null
                androidx.compose.foundation.Canvas(
                    Modifier.weight(1f).fillMaxHeight().pointerInput(i) {
                        detectTapGestures(
                            onPress = { held[i] = present; tryAwaitRelease(); held[i] = false },
                            onTap = { onSelect(i) },
                        )
                    },
                ) {
                    val cx = size.width / 2
                    val ch = cardH.toPx(); val cw = ch * 0.70f
                    if (!present) {
                        drawRoundRect(McBlue.copy(alpha = 0.35f), topLeft = androidx.compose.ui.geometry.Offset(cx - cw / 2, 12.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(cw, ch), cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
                    }
                    val base = 12.dp.toPx() + ch + 10.dp.toPx()
                    if (i == selected) drawLine(McBlue.copy(alpha = 0.8f), androidx.compose.ui.geometry.Offset(cx - 14.dp.toPx(), base),
                        androidx.compose.ui.geometry.Offset(cx + 14.dp.toPx(), base), 2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                    val n = measurer.measure("${i + 1}", androidx.compose.ui.text.TextStyle(
                        color = if (i == selected) McInk else McInk2, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                    drawText(n, topLeft = androidx.compose.ui.geometry.Offset(cx - n.size.width / 2f, base + 4.dp.toPx()))
                }
            }
        }
    }
}

/** The Saves | Ícones switch: a pill with the chosen side lit. */
@Composable
private fun McTabs(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf(str("memcard.tab.saves"), str("memcard.tab.icons"))
    Row(
        Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(50))
            .background(McNight.copy(alpha = 0.6f)).border(1.dp, McBlue.copy(alpha = 0.25f), RoundedCornerShape(50)).padding(4.dp),
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            androidx.compose.foundation.layout.Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50))
                    .background(if (on) McBlue else androidx.compose.ui.graphics.Color.Transparent)
                    .controllerFocusable("memcard.tab.$i", RoundedCornerShape(50), onConfirm = { onSelect(i) })
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) McNight else McInk2)
            }
        }
    }
}

@Composable
private fun McEmpty(text: String, action: String?, onAction: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = McInk2, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null && onAction != null) {
            Spacer(Modifier.height(14.dp))
            Text(action, color = McNight, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(McBlue)
                    .controllerFocusable("memcard.pickCard", RoundedCornerShape(50), onConfirm = onAction)
                    .clickable { onAction() }.padding(horizontal = 18.dp, vertical = 10.dp))
        }
    }
}

private val iconCache = object : LinkedHashMap<String, android.graphics.Bitmap>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, android.graphics.Bitmap>?) = size > 40
}

private fun dateText(ms: Long): String =
    runCatching { java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms)) }.getOrDefault("")

private fun sizeText(bytes: Long): String =
    if (bytes >= 1024L * 1024L) "%.1f MB".format(bytes / (1024f * 1024f)) else "${(bytes + 1023) / 1024} KB"

/**
 * One save of the card (owner's choice: big tiles, two a row): its original icon (animated) or, when
 * it has none, a plain mark; the title the game wrote; game code, size and date; what is wrong with
 * it, if anything; and a delete button.
 */
@Composable
private fun SaveTile(card: java.io.File, save: CardSave, onOpen: () -> Unit, onDelete: () -> Unit) {
    val key = card.absolutePath + "|" + save.folder + "|" + save.modified
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.clip(shape)
            .background(androidx.compose.ui.graphics.Color(0xFF0C1730))
            .border(1.dp, McBlue.copy(alpha = 0.25f), shape)
            .controllerFocusable("memcard.save.${save.folder}", shape, onConfirm = onOpen)
            .clickable { onOpen() },
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().aspectRatio(1.25f).background(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(androidx.compose.ui.graphics.Color(0xFF2F6FD6).copy(alpha = if (save.status == SaveStatus.OK) 0.5f else 0.18f), androidx.compose.ui.graphics.Color(0xFF0C1730)),
                ),
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (save.status == SaveStatus.OK) {
                com.armsx2.ui.home.AnimatedPs2Icon(
                    key = key,
                    load = { withContext(Dispatchers.IO) { com.armsx2.memcard.MemcardCovers.loadForViewer(com.armsx2.memcard.MemcardCovers.SaveRef(card, save.folder, save.title, save.serial, save.modified)) } },
                    options = com.armsx2.memcard.Ps2IconRenderer.Options(background = false),
                    aspect = 1f,
                    maxWidth = 256,
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                )
            } else {
                Text(if (save.status == SaveStatus.DAMAGED) "!" else "▢", fontSize = 30.sp, fontWeight = FontWeight.Light,
                    color = if (save.status == SaveStatus.DAMAGED) SaveBad else McInk2)
            }
            // Delete: asks first, and only touches this card.
            Text("🗑", fontSize = 14.sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(32.dp).clip(RoundedCornerShape(10.dp))
                    .background(McNight.copy(alpha = 0.7f)).border(1.dp, McBlue.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                    .controllerFocusable("memcard.save.${save.folder}.delete", RoundedCornerShape(10.dp), onConfirm = onDelete)
                    .clickable { onDelete() }.padding(top = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(save.title.replace('\n', ' '), color = McInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(save.serial ?: save.folder, sizeText(save.size), save.modified.takeIf { it > 0 }?.let { dateText(it) }).joinToString(" · "),
                color = McInk2, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            when (save.status) {
                SaveStatus.NO_ICON -> Text(str("memcard.save.noIcon"), color = SaveWarn, fontSize = 11.sp)
                SaveStatus.DAMAGED -> Text(str("memcard.save.damaged"), color = SaveBad, fontSize = 11.sp)
                SaveStatus.OK -> Unit
            }
        }
    }
}

private val SaveWarn = androidx.compose.ui.graphics.Color(0xFFFFC266)
private val SaveBad = androidx.compose.ui.graphics.Color(0xFFFF8A8A)

/** One original icon of the card, as it is (square, animated), for the Ícones tab. */
@Composable
private fun IconTile(card: java.io.File, save: CardSave, onOpen: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    androidx.compose.foundation.layout.Box(
        Modifier.aspectRatio(1f).clip(shape)
            .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(androidx.compose.ui.graphics.Color(0xFF2F6FD6).copy(alpha = 0.4f), androidx.compose.ui.graphics.Color(0xFF0C1730))))
            .border(1.dp, McBlue.copy(alpha = 0.2f), shape)
            .controllerFocusable("memcard.icon.${save.folder}", shape, onConfirm = onOpen)
            .clickable { onOpen() },
    ) {
        com.armsx2.ui.home.AnimatedPs2Icon(
            key = "icon:" + card.absolutePath + "|" + save.folder + "|" + save.modified,
            load = { withContext(Dispatchers.IO) { com.armsx2.memcard.MemcardCovers.loadForViewer(com.armsx2.memcard.MemcardCovers.SaveRef(card, save.folder, save.title, save.serial, save.modified)) } },
            options = com.armsx2.memcard.Ps2IconRenderer.Options(background = false),
            aspect = 1f,
            maxWidth = 192,
            modifier = Modifier.fillMaxSize().padding(6.dp),
        )
    }
}

/**
 * A save's icon, big and turning, as the Memória tab's icon museum showed it (owner's choice, 11/12):
 * the real 3D icon from the card, the save's title, its card and when it was saved.
 */
@Composable
private fun SaveIconModal(card: java.io.File, save: CardSave, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val icon by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, card.absolutePath, save.folder) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                com.armsx2.memcard.Ps2MemoryCard.open(card)?.use { c ->
                    val s = c.saves().firstOrNull { it.folder == save.folder } ?: return@use null
                    val sys = com.armsx2.memcard.Ps2IconSys.parse(s.read("icon.sys")) ?: return@use null
                    val ic = com.armsx2.memcard.Ps2Icon.parse(s.read(sys.iconNormal)) ?: return@use null
                    val px = com.armsx2.memcard.Ps2IconRenderer.render(ic, sys, 384, 384, com.armsx2.memcard.Ps2IconRenderer.Options(background = false))
                    android.graphics.Bitmap.createBitmap(px, 384, 384, android.graphics.Bitmap.Config.ARGB_8888)
                }
            }.getOrNull()
        }
    }
    val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "save-spin")
    val turn by spin.animateFloat(
        -24f, 24f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(3200), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "save-spin-y",
    )
    com.armsx2.ui.common.PadModal(key = "memcard-save-icon", onDismiss = onDismiss, initialFocusId = "memcard.save.close") {
        McSheet {
            androidx.compose.foundation.layout.Box(
                Modifier.size(240.dp).align(Alignment.CenterHorizontally)
                    .background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(androidx.compose.ui.graphics.Color(0xFF2F6FD6).copy(alpha = 0.5f), androidx.compose.ui.graphics.Color.Transparent))),
                contentAlignment = Alignment.Center,
            ) {
                com.armsx2.ui.home.AnimatedPs2Icon(
                    key = "modal:" + card.absolutePath + save.folder,
                    load = { withContext(Dispatchers.IO) { com.armsx2.memcard.MemcardCovers.loadForViewer(com.armsx2.memcard.MemcardCovers.SaveRef(card, save.folder, save.title, save.serial, save.modified)) } },
                    options = com.armsx2.memcard.Ps2IconRenderer.Options(background = false),
                    aspect = 1f,
                    maxWidth = 512,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(save.title.replace('\n', ' '), color = McInk, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
            Text(listOfNotNull(card.name, save.modified.takeIf { it > 0 }?.let { str("memcard.savedAt").format(dateText(it)) }).joinToString(" · "),
                color = McInk2, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp))
            // The save's details: game code, size, and anything wrong with it.
            Text(listOfNotNull(save.serial ?: save.folder, sizeText(save.size), when (save.status) {
                SaveStatus.NO_ICON -> str("memcard.save.noIcon"); SaveStatus.DAMAGED -> str("memcard.save.damaged"); SaveStatus.OK -> null
            }).joinToString(" · "), color = McInk2, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 10.dp))
            McMenuRow("memcard.save.close", "✕", str("action.ok"), onDismiss)
            McMenuRow("memcard.save.delete", "🗑", str("action.delete"), onDelete)
        }
    }
}
