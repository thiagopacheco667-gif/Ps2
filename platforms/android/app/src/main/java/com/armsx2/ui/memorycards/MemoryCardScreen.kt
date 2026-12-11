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
    var menuOpen by remember { mutableStateOf(false) }
    var cardsOpen by remember { mutableStateOf(false) }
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
                RoundAction("←", str("action.back"), onBack)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("NEXUS2", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold, color = McBlue)
                    Text(str("memcard.title"), fontSize = 26.sp, fontWeight = FontWeight.Light, color = McInk, maxLines = 1)
                }
                RoundAction("⋯", str("games.toolbar.more"), { menuOpen = true })
            }
            Spacer(Modifier.height(14.dp))
            com.armsx2.ui.nexus.MemoryCardDock(
                label = str("memcard.selected"),
                value = selected?.file?.name ?: str("memcard.emptySlot"),
                slots = listOf(card1, card2).map { c ->
                    com.armsx2.ui.nexus.DockSlot(c != null, c?.let { com.armsx2.ui.nexus.memoryCardCapacity(it.file) })
                },
                selected = selSlot,
                leds = com.armsx2.ui.nexus.DockLeds.Selected,
                onSlot = { selSlot = it },
                onClick = { cardsOpen = true },
                modifier = Modifier.fillMaxWidth().height(96.dp)
                    .controllerFocusable("memcard.dock", onConfirm = { selSlot = 1 - selSlot }),
            )
            Spacer(Modifier.height(16.dp))
            CardSaves(selected, Modifier.weight(1f).fillMaxWidth(), onPickCard = { cardsOpen = true })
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

/** One save inside a card, as the card's directory lists it. */
private class CardSave(val folder: String, val title: String, val serial: String?, val modified: Long)

/**
 * The saves inside the selected card (owner's design: big, two a row): each with its real PS2 save
 * icon (drawn from the card's icon.sys / icon file), the title the game wrote, and when it was saved —
 * then the save states labelled with this card, if any. Reads the card off the main thread.
 */
@Composable
private fun CardSaves(card: MemoryCardItem?, modifier: Modifier, onPickCard: () -> Unit) {
    val file = card?.file
    val saves by androidx.compose.runtime.produceState<List<CardSave>?>(null, file?.absolutePath, file?.lastModified()) {
        value = if (file == null) emptyList() else withContext(Dispatchers.IO) {
            runCatching {
                com.armsx2.memcard.Ps2MemoryCard.open(file)?.use { c ->
                    c.saves().mapNotNull { save ->
                        val sys = com.armsx2.memcard.Ps2IconSys.parse(save.read("icon.sys")) ?: return@mapNotNull null
                        CardSave(save.folder, sys.title.ifBlank { save.folder }, save.serial, save.modifiedMillis)
                    }.sortedByDescending { it.modified }
                }.orEmpty()
            }.getOrDefault(emptyList())
        }
    }
    // Every save state (owner's choice, 11/12: seen here, no "Gerenciar" needed), newest first; the
    // ones put on this card first.
    val states by androidx.compose.runtime.produceState(emptyList<java.io.File>(), file?.name) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val all = com.armsx2.ui.saves.SaveCatalog.scan(com.armsx2.runtime.MainActivityRuntime.instance?.applicationContext ?: return@runCatching emptyList())
                    .filter { !it.isBackup }.sortedByDescending { it.modified }.map { it.file }
                val mine = file?.name?.let { n -> all.filter { com.armsx2.ui.saves.SaveStateCards.cardOf(it.absolutePath).equals(n, true) } }.orEmpty()
                mine + (all - mine.toSet())
            }.getOrDefault(emptyList())
        }
    }
    var open by remember { mutableStateOf<CardSave?>(null) }
    open?.let { sv -> if (file != null) SaveIconModal(file, sv) { open = null } }
    Column(modifier) {
        // Two tabs (owner's design, 11/12): Saves (the save states, big, side by side) and Ícones
        // (the saves inside the selected card, as their 3D icons). One shows at a time.
        var tab by remember { mutableIntStateOf(0) }
        McTabs(tab) { tab = it }
        Spacer(Modifier.height(14.dp))
        val list = saves
        if (tab == 0) {
            Column(Modifier.fillMaxWidth()) {
                Text(str("nexus.saves.states").uppercase(), fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold,
                    color = McBlue, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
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
                            Text(str("nexus.saves.manageStates"), color = McBlue, fontSize = 12.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                }
                if (states.isEmpty()) Text(str("nexus.saves.statesEmpty"), color = McInk2, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp, top = 10.dp))
            }
        } else when {
            file == null -> McEmpty(str("memcard.emptySlot.body"), str("memcard.allCards"), onPickCard)
            list == null -> McEmpty(str("memcard.viewer.loading"), null, null)
            else -> Column(Modifier.fillMaxSize()) {
                Text(str("memcard.iconsIn").format(file.name).uppercase(), fontSize = 11.sp, letterSpacing = 2.sp,
                    fontWeight = FontWeight.SemiBold, color = McBlue, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, bottom = 10.dp))
                if (list.isEmpty()) Text(str("memcard.noSaves"), color = McInk2, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(list.size, key = { "save:" + list[it].folder }) { i -> SaveTile(file, list[i]) { open = list[i] } }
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

@Composable
private fun SaveTile(card: java.io.File, save: CardSave, onOpen: () -> Unit) {
    val key = card.absolutePath + "|" + save.folder + "|" + save.modified
    val icon by androidx.compose.runtime.produceState(synchronized(iconCache) { iconCache[key] }, key) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching {
                com.armsx2.memcard.Ps2MemoryCard.open(card)?.use { c ->
                    val s = c.saves().firstOrNull { it.folder == save.folder } ?: return@use null
                    val sys = com.armsx2.memcard.Ps2IconSys.parse(s.read("icon.sys")) ?: return@use null
                    val ic = com.armsx2.memcard.Ps2Icon.parse(s.read(sys.iconNormal)) ?: return@use null
                    val px = com.armsx2.memcard.Ps2IconRenderer.render(ic, sys, 192, 192, com.armsx2.memcard.Ps2IconRenderer.Options(background = false))
                    android.graphics.Bitmap.createBitmap(px, 192, 192, android.graphics.Bitmap.Config.ARGB_8888)
                }
            }.getOrNull()?.also { b -> synchronized(iconCache) { iconCache[key] = b } }
        }
    }
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.clip(shape)
            .background(androidx.compose.ui.graphics.Color(0xFF0C1730))
            .border(1.dp, McBlue.copy(alpha = 0.25f), shape)
            .controllerFocusable("memcard.save.${save.folder}", shape, onConfirm = onOpen)
            .clickable { onOpen() },
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().aspectRatio(1.15f).background(
                androidx.compose.ui.graphics.Brush.radialGradient(
                    listOf(androidx.compose.ui.graphics.Color(0xFF2F6FD6).copy(alpha = 0.55f), androidx.compose.ui.graphics.Color(0xFF0C1730)),
                ),
            ),
            contentAlignment = Alignment.Center,
        ) {
            icon?.let {
                androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(8.dp),
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit)
            }
            Text(str("memcard.badge.icon"), fontSize = 9.sp, letterSpacing = 2.sp, color = McBlue,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(50))
                    .background(McNight.copy(alpha = 0.7f)).padding(horizontal = 7.dp, vertical = 3.dp))
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(save.title.replace('\n', ' '), color = McInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (save.modified > 0) Text(str("memcard.savedAt").format(dateText(save.modified)), color = McInk2, fontSize = 11.sp, maxLines = 1)
        }
    }
}

@Composable
private fun StateTile(file: java.io.File) {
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
    Column(Modifier.width(170.dp).clip(shape).background(androidx.compose.ui.graphics.Color(0xFF0C1730)).border(1.dp, McBlue.copy(alpha = 0.25f), shape)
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

/**
 * A save's icon, big and turning, as the Memória tab's icon museum showed it (owner's choice, 11/12):
 * the real 3D icon from the card, the save's title, its card and when it was saved.
 */
@Composable
private fun SaveIconModal(card: java.io.File, save: CardSave, onDismiss: () -> Unit) {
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
                icon?.let {
                    androidx.compose.foundation.Image(it.asImageBitmap(), null,
                        Modifier.fillMaxSize().graphicsLayer { rotationY = turn; cameraDistance = 12f * density })
                }
            }
            Text(save.title.replace('\n', ' '), color = McInk, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
            Text(listOfNotNull(card.name, save.modified.takeIf { it > 0 }?.let { str("memcard.savedAt").format(dateText(it)) }).joinToString(" · "),
                color = McInk2, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 10.dp))
            McMenuRow("memcard.save.close", "✕", str("action.ok"), onDismiss)
        }
    }
}
