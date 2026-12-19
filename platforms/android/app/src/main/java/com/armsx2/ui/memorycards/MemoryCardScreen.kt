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
internal fun MemoryCardScreen(
    onBack: () -> Unit,
    game: GameInfo? = null,
    viewModel: MemoryCardViewModel = viewModel(),
    motion: McMotion? = null,
    startSlot: Int = 0,
) {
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
    // Which slot's card is open (owner, 18/12 choice 16): the screen opens straight on the card that was tapped.
    var importOpen by remember { mutableStateOf(false) }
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
    // Opened from anywhere but the Início's slots, the screen runs its own opening (the editor's path without the flight).
    val reduced = com.armsx2.ui.home.rememberReducedMotion()
    val own = remember(motion) { if (motion == null) McMotion(reduced) else null }
    val m = motion ?: own!!
    LaunchedEffect(Unit) {
        viewModel.refresh()
        if (own != null) {
            val present = listOf(slotCard(1) != null, slotCard(2) != null)
            val slot = if (!present[startSlot] && present[1 - startSlot]) 1 - startSlot else startSlot
            if (reduced) own.openStill(slot, present) else own.openPlain(slot, present)
        }
    }
    if (own != null) McClock(own)
    var openSave by remember { mutableStateOf<Pair<java.io.File, CardSave>?>(null) }
    val data = listOf(rememberCardData(card1, savesRevision), rememberCardData(card2, savesRevision))
    McScreenContent(
        motion = m,
        cards = listOf(card1, card2),
        data = data,
        library = rememberLibrary(),
        revision = savesRevision,
        onBack = onBack,
        onMenu = { id ->
            when (id) {
                "new" -> createDialog = true
                "import" -> importOpen = true
                "backups" -> (if (m.selected == 0) card1 else card2)?.let { backupsTarget = it } ?: run { cardsOpen = true }
                else -> cardsOpen = true
            }
        },
        onOpenSave = { f, sv -> openSave = f to sv },
        onPickCard = { cardsOpen = true },
    )
    openSave?.let { (f, sv) -> SaveActions(f, sv, onClose = { openSave = null }, onChanged = { savesRevision++ }) }

    if (importOpen) {
        com.armsx2.ui.common.PadModal(key = "memcard-import", onDismiss = { importOpen = false }, initialFocusId = "memcard.menu.file") {
            McSheet {
                McMenuRow("memcard.menu.file", "⇩", str("memcard.importFile")) { importOpen = false; importer.launch(arrayOf("application/octet-stream", "*/*")) }
                McMenuRow("memcard.menu.folder", "▣", str("memcard.importFolder")) { importOpen = false; folderImporter.launch(null) }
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
internal fun McSheet(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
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
internal fun McMenuRow(id: String, glyph: String, label: String, onClick: () -> Unit) {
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
internal enum class SaveStatus { OK, NO_ICON, DAMAGED }

/** One save inside a card, as the card's own directory lists it. */
internal class CardSave(
    val folder: String,
    val title: String,
    val serial: String?,
    val modified: Long,
    val size: Long,
    val status: SaveStatus,
)

/** Reads every save on [file] (nothing else: no save states, no other card). */
internal fun readCardSaves(file: java.io.File): List<CardSave> =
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

internal fun vmRunning(): Boolean =
    com.armsx2.runtime.MainActivityRuntime.nativeReady.value &&
        com.armsx2.runtime.MainActivityRuntime.eState.value != com.armsx2.EmuState.STOPPED

internal fun mb(bytes: Long): String = "%.1f MB".format(bytes / (1024f * 1024f))

private val iconCache = object : LinkedHashMap<String, android.graphics.Bitmap>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, android.graphics.Bitmap>?) = size > 40
}

internal fun dateText(ms: Long): String =
    runCatching { java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms)) }.getOrDefault("")

internal fun sizeText(bytes: Long): String =
    if (bytes >= 1024L * 1024L) "%.1f MB".format(bytes / (1024f * 1024f)) else "${(bytes + 1023) / 1024} KB"

private val SaveWarn = androidx.compose.ui.graphics.Color(0xFFFFC266)
private val SaveBad = androidx.compose.ui.graphics.Color(0xFFFF8A8A)

/**
 * A save's icon, big and turning, as the Memória tab's icon museum showed it (owner's choice, 11/12):
 * the real 3D icon from the card, the save's title, its card and when it was saved.
 */
@Composable
internal fun SaveIconModal(card: java.io.File, save: CardSave, onDelete: () -> Unit, onDismiss: () -> Unit) {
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

/**
 * A save opened from the card's grid: its icon, details and Excluir (the existing panel), and the delete itself, which
 * first copies the card to the backups and puts that copy back if the delete does not check out (owner's choice).
 */
@Composable
internal fun SaveActions(file: java.io.File, save: CardSave, onClose: () -> Unit, onChanged: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    // While the delete runs nothing is shown, but this stays composed so its work is not cancelled.
    var busy by remember { mutableStateOf(false) }
    if (busy) return
    if (!confirm) SaveIconModal(file, save, onDelete = { confirm = true }, onDismiss = onClose)
    else com.armsx2.ui.common.ConfirmOverlay(
        title = str("memcard.save.delete.title"),
        message = str("memcard.save.delete.body").format(save.title.replace('\n', ' '), file.name),
        confirmLabel = str("action.delete"),
        destructive = true,
        idPrefix = "memcard-save-delete",
        onDismiss = onClose,
        onConfirm = {
            if (vmRunning()) {
                android.widget.Toast.makeText(context, com.armsx2.i18n.I18n.get("memcard.save.delete.running"), android.widget.Toast.LENGTH_LONG).show()
                onClose()
                return@ConfirmOverlay
            }
            busy = true
            scope.launch {
                val msg = withContext(Dispatchers.IO) {
                    val snap = runCatching {
                        com.armsx2.MemoryCardBackup.snapshot(context, file, com.armsx2.MemoryCardBackup.Reason.MANUAL, game = null)
                    }.getOrNull() ?: return@withContext com.armsx2.i18n.I18n.get("memcard.save.delete.noBackup")
                    if (com.armsx2.memcard.Ps2MemoryCard.deleteSave(file, save.folder)) com.armsx2.i18n.I18n.get("memcard.save.deleted")
                    else {
                        runCatching { com.armsx2.MemoryCardBackup.restore(context, snap) }
                        com.armsx2.i18n.I18n.get("memcard.save.delete.failed")
                    }
                }
                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                onChanged()
                onClose()
            }
        },
    )
}
