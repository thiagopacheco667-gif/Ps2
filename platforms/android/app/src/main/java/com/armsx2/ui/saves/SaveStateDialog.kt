package com.armsx2.ui.saves

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.i18n.str
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.settings.controllerFocusable
import com.armsx2.ui.nexus.drawRealCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kr.co.iefriends.pcsx2.NativeApp

private val SNight = Color(0xFF050B1C)
private val SPanel = Color(0xFF0C1730)
private val SBlue = Color(0xFF8CC0FF)
private val SInk = Color(0xFFEAF2FF)
private val SInk2 = Color(0xFFA9BBDA)
private val SOrange = Color(0xFFFFCF8A)
private val SGreen = Color(0xFF4BE37A)

private const val SLOTS = 10

/** What one of the ten state slots holds: its picture and when it was written (0 = empty). */
private class SlotInfo(val image: Bitmap?, val stamp: Long) { val used get() = stamp > 0L }

/**
 * Saving a state, as the owner designed it (11/12): a window over the game, the game itself blurred
 * behind it, with
 *  - the picture of this moment (the frame the pause menu captured) under "AGORA";
 *  - the ten slots as little tiles with the picture each one holds (empty ones dashed with a "+"),
 *    the first free one picked;
 *  - a warning when the picked slot already holds a state: what it replaces, with its picture and date;
 *  - which memory card to put it on (the two cards in the slots) — the chosen one goes into its slot,
 *    its light blinking green;
 *  - Cancel / Save.
 * A state is a snapshot kept in the save-state folder, not on a card: the card is a label
 * (SaveStateCards) so the Memory Card screen can list it with that card.
 */
@Composable
internal fun SaveStateDialog(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val now = com.armsx2.ui.InGameOverlay.menuBackdrop.value
    val title = MainActivityRuntime.currentGame.value?.title
    val slots by produceState<List<SlotInfo>?>(null) {
        value = withContext(Dispatchers.IO) {
            (0 until SLOTS).map { slot ->
                val path = runCatching { NativeApp.getGamePathSlot(slot) }.getOrNull()
                val stamp = path?.takeIf { it.isNotEmpty() }?.let { p ->
                    runCatching { java.io.File(p).takeIf { it.isFile }?.lastModified() ?: 0L }.getOrDefault(0L)
                } ?: 0L
                val image = if (stamp > 0L) runCatching {
                    val bytes = NativeApp.getImageSlot(slot)
                    if (bytes == null || bytes.isEmpty()) null else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull() else null
                SlotInfo(image, stamp)
            }
        }
    }
    // The two cards in the console's slots (global settings), by name.
    val cards = remember {
        runCatching {
            val sys = com.armsx2.config.ConfigStore.loadGlobal().system
            listOfNotNull(
                sys.memoryCardSlot1Filename.takeIf { sys.memoryCardSlot1Enabled && it.isNotBlank() },
                sys.memoryCardSlot2Filename.takeIf { sys.memoryCardSlot2Enabled && it.isNotBlank() },
            )
        }.getOrDefault(emptyList())
    }
    var pick by remember { mutableIntStateOf(-1) }
    LaunchedEffect(slots) {
        val s = slots ?: return@LaunchedEffect
        if (pick < 0) pick = s.indexOfFirst { !it.used }.takeIf { it >= 0 } ?: MainActivityRuntime.currentSaveSlot.value.coerceIn(0, SLOTS - 1)
    }
    var card by remember { mutableIntStateOf(0) }
    var failure by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    // A short camera flash on the picture of the moment as the window opens.
    val flash = remember { Animatable(0.7f) }
    LaunchedEffect(Unit) { flash.animateTo(0f, tween(520, easing = FastOutSlowInEasing)) }

    val save: () -> Unit = save@{
        if (saving || pick < 0) return@save
        saving = true
        val slot = pick
        val cardName = cards.getOrNull(card)
        scope.launch(Dispatchers.IO) {
            val ok = runCatching { NativeApp.saveStateToSlot(slot) }.getOrDefault(false)
            if (ok) com.armsx2.NexusSons.salvar()
            val busy = !ok && runCatching { NativeApp.isMemcardBusy() }.getOrDefault(false)
            val hardcore = !ok && runCatching { NativeApp.isHardcoreMode() }.getOrDefault(false)
            if (ok && cardName != null) runCatching {
                NativeApp.getGamePathSlot(slot)?.takeIf { it.isNotBlank() }?.let { SaveStateCards.tag(it, cardName) }
            }
            withContext(Dispatchers.Main) {
                saving = false
                if (ok) {
                    MainActivityRuntime.currentSaveSlot.value = slot
                    onBack()
                } else {
                    failure = when {
                        hardcore -> "savestate.error.hardcore"
                        busy -> "savestate.error.memcardBusy"
                        else -> "savestate.error.save"
                    }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(SNight)) {
        // The game behind, blurred and dimmed towards the edges.
        now?.let {
            Image(it.asImageBitmap(), null, Modifier.fillMaxSize().blur(22.dp), contentScale = ContentScale.Crop)
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(listOf(Color(0xFF2F6FD6).copy(alpha = 0.30f), SNight.copy(alpha = 0.88f)), radius = 1600f),
            ),
        )
        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier.align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
                .widthIn(max = 440.dp)
                .clip(shape)
                .background(SPanel.copy(alpha = 0.96f))
                .border(1.dp, SBlue.copy(alpha = 0.33f), shape)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Text("SAVE STATE", fontSize = 9.sp, letterSpacing = 3.sp, color = SBlue)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(120.dp, 72.dp).clip(RoundedCornerShape(12.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF2F6FD6), SPanel)))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(12.dp)),
                ) {
                    now?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash.value)))
                    Text(
                        str("savestate.dialog.now"), fontSize = 8.sp, letterSpacing = 2.sp, color = SInk,
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(CircleShape)
                            .background(SNight.copy(alpha = 0.75f)).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    title?.let { str("savestate.dialog.title").format(it) } ?: str("savestate.title.save"),
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = SInk, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
            }

            Text(str("savestate.dialog.slot"), fontSize = 9.sp, letterSpacing = 2.sp, color = SInk2)
            val list = slots
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(SLOTS) { i ->
                    SlotChip(i, list?.getOrNull(i), i == pick) { pick = i; failure = null }
                }
            }
            val old = list?.getOrNull(pick)
            if (old != null && old.used) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFFBE5A).copy(alpha = 0.10f))
                        .border(1.dp, Color(0xFFFFBE5A).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(52.dp, 32.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF2A3550))) {
                        old.image?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        str("savestate.dialog.replaces").format(formatSlotStamp(old.stamp) ?: "—"),
                        fontSize = 12.sp, color = SOrange,
                    )
                }
            }

            if (cards.isNotEmpty()) {
                Text(str("savestate.dialog.card"), fontSize = 9.sp, letterSpacing = 2.sp, color = SInk2)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    cards.forEachIndexed { i, name ->
                        CardOption(name, i == card, Modifier.weight(1f)) { card = i }
                    }
                }
            }

            failure?.let { Text(str(it), fontSize = 13.sp, color = Color(0xFFFFB4A2)) }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    str("action.cancel"), fontSize = 14.sp, color = SInk2,
                    modifier = Modifier.clip(CircleShape)
                        .controllerFocusable("savestate.dialog.cancel", CircleShape, onConfirm = onBack)
                        .clickable { onBack() }.padding(horizontal = 14.dp, vertical = 10.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    str("savestate.dialog.save"), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = SNight,
                    modifier = Modifier.clip(CircleShape).background(if (saving) SBlue.copy(alpha = 0.5f) else SBlue)
                        .controllerFocusable("savestate.dialog.save", CircleShape, onConfirm = save)
                        .clickable { save() }.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}

/** One slot as a little tile: its picture (or dashed and "+" when empty), its number, lit when picked. */
@Composable
private fun SlotChip(slot: Int, info: SlotInfo?, picked: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    val used = info?.used == true
    Box(
        Modifier.size(58.dp, 44.dp)
            .drawBehind {
                if (picked) {
                    drawRoundRect(SBlue.copy(alpha = 0.35f), topLeft = Offset(-4.dp.toPx(), -4.dp.toPx()),
                        size = Size(size.width + 8.dp.toPx(), size.height + 8.dp.toPx()), cornerRadius = CornerRadius(12.dp.toPx()))
                }
                if (!used) {
                    drawRoundRect(SBlue.copy(alpha = 0.32f), cornerRadius = CornerRadius(9.dp.toPx()),
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))))
                }
            }
            .clip(shape)
            .background(if (used) Brush.linearGradient(listOf(Color(0xFF3D5C94), SPanel)) else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
            .then(if (picked) Modifier.border(2.dp, SBlue, shape) else if (used) Modifier.border(1.dp, SBlue.copy(alpha = 0.3f), shape) else Modifier)
            .controllerFocusable("savestate.dialog.slot.$slot", shape, onConfirm = onClick)
            .clickable { onClick() },
    ) {
        info?.image?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (!used) Text("+", fontSize = 15.sp, color = Color(0xFF5A6680), modifier = Modifier.align(Alignment.Center))
        Text(
            "${slot + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (used) SInk else Color(0xFF5A6680),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 5.dp, bottom = 2.dp),
        )
    }
}

/** A card to put the state on: a little slot with the card in it; the chosen one goes in, light green. */
@Composable
private fun CardOption(name: String, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val loop = rememberInfiniteTransition(label = "card-insert")
    val insert by loop.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "card-insert-y",
    )
    val blink by loop.animateFloat(1f, 0.25f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "card-led")
    Row(
        modifier.clip(shape)
            .background(
                if (chosen) Brush.verticalGradient(listOf(SBlue.copy(alpha = 0.22f), SBlue.copy(alpha = 0.06f)))
                else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.04f))),
            )
            .border(if (chosen) 1.5.dp else 1.dp, if (chosen) SBlue else SBlue.copy(alpha = 0.25f), shape)
            .controllerFocusable("savestate.dialog.card.$name", shape, onConfirm = onClick)
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(26.dp, 36.dp)) {
            val mouthTop = size.height - 9.dp.toPx()
            // The card, sliding into the slot when chosen (down, then a pause, then again).
            val dy = if (chosen) {
                val t = ((insert - 0.15f) / 0.40f).coerceIn(0f, 1f)
                -6.dp.toPx() + t * 16.dp.toPx()
            } else 0f
            clipRect(bottom = mouthTop + 4.dp.toPx()) {
                translate(left = 3.dp.toPx(), top = dy) {
                    drawRealCard(Size(size.width - 6.dp.toPx(), 26.dp.toPx()), Offset.Zero, null, null)
                }
            }
            // The slot's mouth over it.
            drawRoundRect(Color(0xFF6A7488), topLeft = Offset(0f, mouthTop), size = Size(size.width, 3.dp.toPx()), cornerRadius = CornerRadius(2.dp.toPx()))
            drawRoundRect(Color.Black, topLeft = Offset(0f, mouthTop + 3.dp.toPx()), size = Size(size.width, 3.dp.toPx()))
            drawRoundRect(Color(0xFF1A1F2A), topLeft = Offset(0f, mouthTop + 6.dp.toPx()), size = Size(size.width, 3.dp.toPx()), cornerRadius = CornerRadius(2.dp.toPx()))
        }
        Spacer(Modifier.width(10.dp))
        Text(name, fontSize = 12.sp, color = SInk, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(7.dp).clip(CircleShape)
                .background(if (chosen) SGreen.copy(alpha = blink) else Color(0xFF1E232D)),
        )
    }
}
