package com.armsx2.ui.memorycards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.armsx2.GameInfo
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.ui.settings.controllerFocusable
import com.armsx2.ui.theme.NexusInter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * The Memory Card screen as the owner approved it in the editor (19/12, third stage of taking the editor to the app):
 * opened straight on the card from MC1 of the Início (choice 16), the PS2 front in its real proportions with the card
 * out of slot 1 and facing you (choice 17 and 19/12 00:59), the green LED, the guide line with its bend, the card's
 * panel, and its saves below in two tabs. Sizes are the editor's (its phone is 443 x 986 with a 32 px status bar; one
 * editor px = 1 dp here) and the editor's own fonts and colours on this screen: Inter, not the 9 improvements, which
 * the editor leaves out of this screen (q.js skips #mcscr).
 */

/** The editor's console pictures: 822 x 334 for a 411 x 167 stage (see tools/nexus_memcard_frames.py). */
internal object McFrames {
    const val W = 822f
    const val H = 334f
    /** Card of slot 1 in each pose (0 = in, 1..4, 5 = out at 28 degrees, 6 = out and pushed 3.5 mm in): crop in the picture. */
    val cards = intArrayOf(R.drawable.mc_card_0, R.drawable.mc_card_1, R.drawable.mc_card_2, R.drawable.mc_card_3,
        R.drawable.mc_card_4, R.drawable.mc_card_5, R.drawable.mc_card_p)
    val offsets = arrayOf(IntOffset(365, 169), IntOffset(365, 167), IntOffset(363, 167), IntOffset(363, 167),
        IntOffset(363, 166), IntOffset(363, 157), IntOffset(362, 156))
    /** Where things are on the stage, as fractions of it (the editor's MT, measured on the same render). */
    val slotX = floatArrayOf(0.5127603f, 0.6850245f)
    val slotY = 0.5392282f
    val ledX = floatArrayOf(0.5879303f, 0.7575101f)
    val ledY = 0.5384882f
    val bottom1Y = 0.5863486f
    /** Slot 2 is the same opening 141.6 px to the right: its card is slot 1's, moved. */
    val slot2Shift = (slotX[1] - slotX[0]) * W
    /** The card out of slot 1 in the last pose: x 364..480, y 159..235 (the editor's TG, its landing place). */
    const val OutCx = (364f + 480f) / 2f
    const val OutCy = (159f + 235f) / 2f
    const val OutW = 480f - 364f - 8f
    const val OutH = 235f - 159f
}

/** The screen's layout in dp for a screen [w] wide whose content starts [top] below the status bar's top. */
internal class McGeom(val w: Float, val top: Float) {
    val stageL = 16f
    val stageW = w - 32f
    val stageH = stageW * McFrames.H / McFrames.W
    val stageT = top + 84f
    /** dp per picture pixel. */
    val k = stageW / McFrames.W
    fun slotX(i: Int) = stageL + McFrames.slotX[i] * stageW
    fun ledX(i: Int) = stageL + McFrames.ledX[i] * stageW
    val ledY get() = stageT + McFrames.ledY * stageH
    val dotY get() = max(stageT + McFrames.bottom1Y * stageH + 4f, top + 211f)
    val columnT get() = top + 298f
    /** The card out of slot [i]: centre, width and height in dp (where the flying card lands). */
    fun outCx(i: Int) = stageL + (McFrames.OutCx + if (i == 1) McFrames.slot2Shift else 0f) * k
    val outCy get() = stageT + McFrames.OutCy * k
    val outW get() = McFrames.OutW * k
    val outH get() = McFrames.OutH * k
}

internal val McNightC = Color(0xFF050B1C)
private val McBlueC = Color(0xFF8CC0FF)
private val McInkC = Color(0xFFEAF2FF)
private val McInk2C = Color(0xFFA9BBDA)
private val McMuteC = Color(0xFF8A9BBD)
private val McPanelC = Color(0xE00C1730)   // rgba(12,23,48,.88)
private val McTileC = Color(0xB80C1730)    // rgba(12,23,48,.72)
private val McKey = Brush.verticalGradient(0f to Color(0xFF2A3756), 0.55f to Color(0xFF1A2440), 1f to Color(0xFF141C34))

/** One card as the screen shows it: its file, saves and space (read off the main thread). */
internal class McCardData(val saves: List<CardSave>, val space: com.armsx2.memcard.Ps2MemoryCard.Space?)

@Composable
internal fun rememberCardData(card: MemoryCardItem?, revision: Int): McCardData? {
    val file = card?.file
    val data by produceState<McCardData?>(null, file?.absolutePath, file?.lastModified(), revision) {
        value = if (file == null) null else withContext(Dispatchers.IO) {
            McCardData(runCatching { readCardSaves(file) }.getOrDefault(emptyList()), runCatching { com.armsx2.memcard.Ps2MemoryCard.space(file) }.getOrNull())
        }
    }
    return data
}

@Composable
internal fun rememberLibrary(): Map<String, GameInfo> {
    val lib by produceState<Map<String, GameInfo>>(emptyMap()) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val ctx = com.armsx2.runtime.MainActivityRuntime.instance?.applicationContext ?: return@runCatching emptyMap()
                com.armsx2.data.library.GameLibraryRepository(ctx).loadCached().games.mapNotNull { g -> g.serial?.uppercase()?.let { it to g } }.toMap()
            }.getOrDefault(emptyMap())
        }
    }
    return lib
}

/** "hoje 08:40" or "17/12 22:40", as the editor writes save times. */
internal fun mcWhen(ms: Long, capital: Boolean = false): String {
    if (ms <= 0) return ""
    val cal = java.util.Calendar.getInstance()
    val today = cal.get(java.util.Calendar.YEAR) * 400 + cal.get(java.util.Calendar.DAY_OF_YEAR)
    cal.timeInMillis = ms
    val day = cal.get(java.util.Calendar.YEAR) * 400 + cal.get(java.util.Calendar.DAY_OF_YEAR)
    val hm = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms))
    return if (day == today) com.armsx2.i18n.I18n.get(if (capital) "memcard.whenToday.cap" else "memcard.whenToday").replace("{t}", hm)
    else java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms))
}

/** "164 KB" or "1,1 MB". */
internal fun mcSize(bytes: Long): String =
    if (bytes >= 1024L * 1024L) "%.1f MB".format(bytes / (1024f * 1024f)) else "${(bytes + 1023) / 1024} KB"

/**
 * Everything on the screen. [present] says which slots hold a card; [cards] the cards themselves; [motion] runs the
 * opening, the taps and the closing. The callbacks open the existing tools (menu, card list, saves).
 */
@Composable
internal fun McScreenContent(
    motion: McMotion,
    cards: List<MemoryCardItem?>,
    data: List<McCardData?>,
    library: Map<String, GameInfo>,
    revision: Int,
    onBack: () -> Unit,
    onMenu: (String) -> Unit,
    onOpenSave: (java.io.File, CardSave) -> Unit,
    onPickCard: () -> Unit,
    statusTop: Dp? = null,
) {
    com.armsx2.ui.home.DesignText {
        val density = LocalDensity.current
        val top = statusTop ?: McOverlay.testStatusTop?.dp ?: with(density) { WindowInsets.statusBars.getTop(this).toDp() }
        val present = cards.map { it != null }
        val english = com.armsx2.EnglishTitles.enabled.value
        var menuOpen by remember { mutableStateOf(false) }
        var toast by remember { mutableStateOf<String?>(null) }
        var toastId by remember { mutableIntStateOf(0) }
        LaunchedEffect(toastId) { if (toast != null) { delay(1200); toast = null } }
        val panel = motion.panelSlot()
        val pcard = cards.getOrNull(panel)
        val pdata = data.getOrNull(panel)
        val last = pdata?.saves?.firstOrNull()
        val lastGame = last?.serial?.uppercase()?.let { library[it] }

        BoxWithConstraints(
            Modifier.fillMaxSize().background(McNightC)
                .graphicsLayer { alpha = motion.screenAlpha(); translationY = motion.screenTy() * density.density },
        ) {
            val g = McGeom(maxWidth.value, top.value)
            // Behind everything: the last game saved on this card, blurred, under a navy shade (editor .mbg / .mshade).
            if (lastGame != null) {
                Box(Modifier.requiredSize(maxWidth + 80.dp, maxHeight + 80.dp).graphicsLayer { alpha = 0.36f }.blur(30.dp)) {
                    com.armsx2.ui.common.GameCoverArt(lastGame, Modifier.fillMaxSize())
                }
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to McNightC.copy(alpha = 0.35f), 0.40f to McNightC.copy(alpha = 0.78f), 0.78f to McNightC, 1f to McNightC)))

            // Header: Voltar, the MEMORY CARD letters with the cards' totals, and "more".
            Row(
                Modifier.padding(start = 22.dp, end = 22.dp).offset(y = top + 8.dp).fillMaxWidth().height(60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McKey("memcard.back", str("action.back"), onBack) { McArrow() }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(str("memcard.screen.title"), maxLines = 1, style = TextStyle(
                        fontFamily = NexusInter, fontWeight = FontWeight.ExtraLight, fontSize = 22.sp, lineHeight = 22.sp, letterSpacing = 0.3.em,
                        brush = Brush.verticalGradient(listOf(Color(0xFFF2F6FF), Color(0xFFAFC2E2)))))
                    Spacer(Modifier.height(9.dp))
                    Text(mcSubtitle(present, data), maxLines = 1, style = TextStyle(fontFamily = NexusInter, fontSize = 11.sp, letterSpacing = 0.04.em, color = McInk2C))
                }
                Spacer(Modifier.width(14.dp))
                McKey("memcard.more", str("games.toolbar.more"), { menuOpen = !menuOpen }) { McDots() }
            }

            McStage(motion, g, present, onSlot = { i ->
                when {
                    i == motion.selected -> motion.wiggle()
                    present[i] -> motion.switchTo(i)
                    else -> { toast = com.armsx2.i18n.I18n.get("memcard.insertSlot").replace("{n}", (i + 1).toString()); toastId++ }
                }
            })

            // The empty slot says so under the console (editor .mempty).
            // Both slots empty: each label keeps to its own slot (they are 70 dp apart), so they never overlap.
            val lw = if (present.none { it }) 68f else 120f
            for (i in 0..1) if (!present[i]) {
                Column(
                    Modifier.offset(x = (g.slotX(i) - lw / 2f).dp, y = (g.top + 258f).dp).width(lw.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val st = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.4.sp, textAlign = TextAlign.Center)
                    Text(str("memcard.slotEmpty.title").replace("{n}", (i + 1).toString()), style = st.copy(color = McBlueC))
                    Text(str("memcard.slotEmpty.hint"), style = st.copy(color = McMuteC))
                }
            }

            McGuide(motion, g)

            // The card's panel, its two tabs and what is on it, rising after the card seats.
            Column(Modifier.offset(y = g.columnT.dp).fillMaxWidth().height(maxHeight - g.columnT.dp)) {
                // Read in the layer, not here: the blocks move every frame without the screen being composed again.
                fun Modifier.rise(i: Int) = graphicsLayer { val r = motion.rise(i); alpha = r.first; translationY = r.second * density.density }
                McPanel(panel, pcard, pdata, last, lastGame, english, Modifier.rise(0))
                var tab by remember { mutableIntStateOf(1) }
                McTabs(tab, { tab = it }, Modifier.rise(1))
                Box(Modifier.weight(1f).fillMaxWidth().rise(2)) {
                    val file = pcard?.file
                    when {
                        file == null -> McNote(str("memcard.emptySlot.body"), str("memcard.allCards"), onPickCard)
                        tab == 1 -> {
                            val list = pdata?.saves
                            if (list == null) McNote(str("memcard.viewer.loading"), null, null)
                            else if (list.isEmpty()) McNote(str("memcard.noSaves"), null, null)
                            else McSaveGrid(file, list, library, english) { onOpenSave(file, it) }
                        }
                        else -> McStatesGrid(file, library, english)
                    }
                }
            }

            if (menuOpen) McMenu(onDismiss = { menuOpen = false }, top = g.top) { id -> menuOpen = false; onMenu(id) }

            toast?.let { m ->
                Text(m, maxLines = 1, style = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color(0xFF071330)),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp).clip(RoundedCornerShape(50)).background(McInkC)
                        .padding(horizontal = 15.dp, vertical = 9.dp))
            }
        }
    }
}

/** "1 cartão · 12 saves · 6,5 MB livres" (editor .msub). */
@Composable
private fun mcSubtitle(present: List<Boolean>, data: List<McCardData?>): String {
    val n = present.count { it }
    val saves = data.sumOf { it?.saves?.size ?: 0 }
    val free = data.mapNotNull { it?.space?.freeBytes }
    val parts = mutableListOf(str(if (n == 1) "memcard.sub.card1" else "memcard.sub.cardsN").replace("{n}", n.toString()))
    if (n > 0) parts += str(if (saves == 1) "memcard.sub.save1" else "memcard.sub.savesN").replace("{n}", saves.toString())
    if (free.isNotEmpty()) parts += str("memcard.sub.free").replace("{v}", "%.1f MB".format(free.sum() / (1024f * 1024f)))
    return parts.joinToString(" · ")
}

/** The round keys of the header (editor .mkey): 50 dp, lit from above, darker while pressed. */
@Composable
private fun McKey(id: String, label: String, onClick: () -> Unit, glyph: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        Modifier.size(50.dp).shadow(6.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape).background(McKey)
            .drawBehind { drawLine(McInkC.copy(alpha = 0.10f), Offset(size.width * 0.25f, 0.5f), Offset(size.width * 0.75f, 0.5f), 1.dp.toPx()) }
            .controllerFocusable(id, RoundedCornerShape(25.dp), onConfirm = onClick)
            .clickable(interactionSource = src, indication = null, onClickLabel = label) { onClick() }
            .drawBehind { if (pressed) drawRect(Color.Black.copy(alpha = 0.14f)) },
        contentAlignment = Alignment.Center,
    ) { glyph() }
}

@Composable
private fun McArrow() = Canvas(Modifier.size(18.dp)) {
    val u = size.width / 18f
    drawPath(Path().apply { moveTo(11f * u, 3.5f * u); lineTo(5.5f * u, 9f * u); lineTo(11f * u, 14.5f * u) }, McInkC,
        style = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

@Composable
private fun McDots() = Canvas(Modifier.size(18.dp)) {
    val u = size.width / 18f
    for (x in floatArrayOf(3.5f, 9f, 14.5f)) drawCircle(McInkC, 1.6f * u, Offset(x * u, 9f * u))
}

/** The PS2 front: the console picture, the cards in their poses, the LED, the floor's glow and the two slots to tap. */
@Composable
private fun McStage(motion: McMotion, g: McGeom, present: List<Boolean>, onSlot: (Int) -> Unit) {
    val console = ImageBitmap.imageResource(R.drawable.mc_console)
    val cards = McFrames.cards.map { ImageBitmap.imageResource(it) }
    val density = LocalDensity.current
    Box(
        Modifier.offset(g.stageL.dp, g.stageT.dp).size(g.stageW.dp, g.stageH.dp)
            .graphicsLayer { translationY = motion.stageTy() * density.density; alpha = motion.stageAlpha() },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // The floor's soft glow under the console (editor .mfloor).
            val fw = size.width * 0.8f; val fh = 26.dp.toPx()
            val ftop = size.height - 16.dp.toPx()
            scale(1f, fh / fw, Offset(size.width / 2f, ftop + fh / 2f)) {
                drawCircle(Brush.radialGradient(0f to Color(0x297FB3FF), 1f to Color.Transparent, center = Offset(size.width / 2f, ftop + fh / 2f), radius = fw / 2f),
                    fw / 2f, Offset(size.width / 2f, ftop + fh / 2f))
            }
            val s = size.width / McFrames.W
            drawImage(console, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.High)
            fun card(slot: Int, frame: Int, a: Float) {
                if (frame < 0 || a <= 0.001f) return
                val o = McFrames.offsets[frame]; val img = cards[frame]
                val x = (o.x + if (slot == 1) McFrames.slot2Shift else 0f) * s
                drawImage(img, dstOffset = IntOffset(x.roundToInt(), (o.y * s).roundToInt()),
                    dstSize = IntSize((img.width * s).roundToInt(), (img.height * s).roundToInt()), alpha = a, filterQuality = FilterQuality.High)
            }
            for (slot in 0..1) {
                if (!present[slot] && motion.tracks[slot].last() < 0) continue
                val (prev, cur, mix) = motion.tracks[slot].at(motion.now)
                if (mix < 1f) card(slot, prev, 1f - mix)
                card(slot, cur, mix)
            }
        }
        // LED (editor .mled): a green dot with its glow beside the slot whose card is out.
        val ls = motion.ledSlot()
        Box(
            Modifier.offset((g.ledX(ls) - g.stageL - 12f).dp, (McFrames.ledY * g.stageH - 12f).dp).size(24.dp)
                .graphicsLayer { alpha = if (present.getOrElse(ls) { false }) motion.ledAlpha() else 0f }
                .drawBehind {
                    drawCircle(Brush.radialGradient(0f to Color(0x734BE37A), 0.65f to Color.Transparent))
                    drawCircle(Color(0xFF4BE37A), 2.5.dp.toPx())
                },
        )
        // The two slots answer a tap (editor .mhit: 15 % wide, from 37 % down, 34 % tall).
        for (i in 0..1) {
            Box(
                Modifier.offset((McFrames.slotX[i] * g.stageW - 0.075f * g.stageW).dp, (0.37f * g.stageH).dp)
                    .size((0.15f * g.stageW).dp, (0.34f * g.stageH).dp).clip(RoundedCornerShape(10.dp))
                    .controllerFocusable("memcard.slot$i", RoundedCornerShape(10.dp), onConfirm = { onSlot(i) })
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClickLabel = str("memcard.slotN").format(i + 1)) { onSlot(i) },
            )
        }
    }
}

/** The guide line (owner, 18/12 08:38): a dot at the open slot's mouth, down, a bend to the left, down to the panel. */
@Composable
private fun McGuide(motion: McMotion, g: McGeom) {
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = motion.guideAlpha() }) {
        val d = density
        val sx = g.slotX(motion.guideSlot()); val t = g.top
        fun p(x: Float, y: Float) = Offset(x * d, y * d)
        val path = Path().apply {
            moveTo(sx * d, g.dotY * d)
            lineTo(sx * d, (t + 266f) * d)
            quadraticTo(sx * d, (t + 274f) * d, (sx - 8f) * d, (t + 274f) * d)
            lineTo(56f * d, (t + 274f) * d)
            quadraticTo(48f * d, (t + 274f) * d, 48f * d, (t + 282f) * d)
            lineTo(48f * d, (t + 298f) * d)
        }
        val pm = PathMeasure().apply { setPath(path, false) }
        val part = Path()
        pm.getSegment(0f, pm.length * motion.guideDraw(), part, true)
        drawPath(part, McBlueC.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
        drawCircle(McBlueC, 2.5f * d, p(sx, g.dotY))
    }
}

/** The card's panel (editor .mpan): slot and state, the card's name, the space bar, and the last save with its cover. */
@Composable
private fun McPanel(slot: Int, card: MemoryCardItem?, data: McCardData?, last: CardSave?, lastGame: GameInfo?, english: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.45f))
            .clip(shape).background(McPanelC).border(1.dp, McBlueC.copy(alpha = 0.18f), shape)
            .drawBehind { drawLine(McInkC.copy(alpha = 0.06f), Offset(22.dp.toPx(), 0.5f), Offset(size.width - 22.dp.toPx(), 0.5f), 1.dp.toPx()) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        val n = slot + 1
        Text(str(if (card != null) "memcard.cap.inUse" else "memcard.cap.empty").replace("{n}", n.toString()),
            style = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.SemiBold, fontSize = 9.5.sp, letterSpacing = 0.16.em, color = McBlueC))
        Spacer(Modifier.height(3.dp))
        Text(if (card != null) str("memcard.cardN").format(n) else str("memcard.emptySlot"), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.Light, fontSize = 20.sp, color = McInkC))
        Spacer(Modifier.height(10.dp))
        val sp = data?.space
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.08f))) {
            if (sp != null && sp.totalBytes > 0) {
                val used = (1f - sp.freeBytes.toFloat() / sp.totalBytes).coerceIn(0f, 1f)
                Box(Modifier.fillMaxWidth(used).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(McBlueC))
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(when {
            sp != null -> str("memcard.free").format(mb(sp.freeBytes), mb(sp.totalBytes))
            card?.file?.isDirectory == true -> com.armsx2.i18n.I18n.get("memcard.type.folder")
            card != null -> card.file.name
            else -> str("memcard.emptySlot.body")
        }, style = TextStyle(fontFamily = NexusInter, fontSize = 12.sp, color = McInk2C))
        if (last != null) {
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(McBlueC.copy(alpha = 0.10f)))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp, 46.dp).clip(RoundedCornerShape(6.dp)).background(McNightC)) {
                    if (lastGame != null) com.armsx2.ui.common.GameCoverArt(lastGame, Modifier.fillMaxSize())
                    else McSaveIcon(card!!.file, last, Modifier.fillMaxSize().padding(2.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    val title = lastGame?.displayTitle(english)?.takeIf { it.isNotBlank() } ?: last.title.replace('\n', ' ')
                    Text(title.uppercase(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.04.em, color = McInkC))
                    Text(str("memcard.lastSave.when").replace("{t}", mcWhen(last.modified)), maxLines = 1,
                        style = TextStyle(fontFamily = NexusInter, fontSize = 11.5.sp, lineHeight = 19.4.sp, color = McInk2C))
                }
            }
        }
    }
}

/** Save states | No cartão (editor .mtabs): the open one in white with a blue line under it. */
@Composable
private fun McTabs(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    Row(modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(26.dp)) {
        listOf(str("memcard.tab.states"), str("memcard.tab.onCard")).forEachIndexed { i, label ->
            val on = i == selected
            Text(label, maxLines = 1,
                style = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = if (on) McInkC else McMuteC),
                modifier = Modifier
                    .controllerFocusable("memcard.tab$i", RoundedCornerShape(6.dp), onConfirm = { onSelect(i) })
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(i) }
                    .drawBehind { if (on) drawRect(McBlueC, Offset(0f, size.height - 2.dp.toPx()), Size(size.width, 2.dp.toPx())) }
                    .padding(top = 8.dp, bottom = 9.dp))
        }
    }
}

/** No cartão: the saves on the card, three a row, each as its game's cover, name, time and size (editor .mgrid). */
@Composable
private fun McSaveGrid(file: java.io.File, list: List<CardSave>, library: Map<String, GameInfo>, english: Boolean, onOpen: (CardSave) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 40.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(list.size, key = { "save:" + list[it].folder }) { i ->
            val sv = list[i]
            val game = sv.serial?.uppercase()?.let { library[it] }
            val shape = RoundedCornerShape(16.dp)
            val src = remember { MutableInteractionSource() }
            val pressed by src.collectIsPressedAsState()
            Column(
                Modifier.graphicsLayer { val s = if (pressed) 0.97f else 1f; scaleX = s; scaleY = s }
                    .clip(shape).background(McTileC).border(1.dp, McBlueC.copy(alpha = 0.14f), shape)
                    .controllerFocusable("memcard.save.${sv.folder}", shape, onConfirm = { onOpen(sv) })
                    .clickable(interactionSource = src, indication = null) { onOpen(sv) }
                    .drawBehind { if (pressed) drawRect(Color.Black.copy(alpha = 0.10f)) }
                    .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(52.dp).shadow(5.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(McNightC), contentAlignment = Alignment.Center) {
                    when {
                        game != null -> com.armsx2.ui.common.GameCoverArt(game, Modifier.fillMaxSize())
                        sv.status == SaveStatus.OK -> McSaveIcon(file, sv, Modifier.fillMaxSize().padding(3.dp))
                        else -> Text(if (sv.status == SaveStatus.DAMAGED) "!" else "▢", fontSize = 18.sp, color = McMuteC)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(game?.displayTitle(english)?.takeIf { it.isNotBlank() } ?: sv.title.replace('\n', ' '), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, color = McInkC, textAlign = TextAlign.Center),
                    modifier = Modifier.fillMaxWidth())
                // An inline span in the editor: its line is the screen's 16 px line (Inter "normal" = 1.21), 19.4 tall.
                Text(listOf(mcWhen(sv.modified, capital = true), mcSize(sv.size)).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = TextStyle(fontFamily = NexusInter, fontSize = 10.5.sp, lineHeight = 19.4.sp, color = McMuteC, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun McSaveIcon(file: java.io.File, sv: CardSave, modifier: Modifier) {
    com.armsx2.ui.home.AnimatedPs2Icon(
        key = "mc:" + file.absolutePath + "|" + sv.folder + "|" + sv.modified,
        load = { withContext(Dispatchers.IO) { com.armsx2.memcard.MemcardCovers.loadForViewer(com.armsx2.memcard.MemcardCovers.SaveRef(file, sv.folder, sv.title, sv.serial, sv.modified)) } },
        options = com.armsx2.memcard.Ps2IconRenderer.Options(background = false), aspect = 1f, maxWidth = 96, modifier = modifier,
    )
}

/**
 * Save states: the emulator's save states, two a row, with their picture, the game and "Estado N · time"; first those
 * made with this card, then the others; and the key to manage them (editor .mst and .mgk).
 */
@Composable
private fun McStatesGrid(file: java.io.File, library: Map<String, GameInfo>, english: Boolean) {
    val states by produceState<List<java.io.File>?>(null, file.name) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val ctx = com.armsx2.runtime.MainActivityRuntime.instance?.applicationContext ?: return@runCatching emptyList()
                val all = com.armsx2.ui.saves.SaveCatalog.scan(ctx).filter { !it.isBackup }.sortedByDescending { it.modified }.map { it.file }
                val mine = all.filter { com.armsx2.ui.saves.SaveStateCards.cardOf(it.absolutePath).equals(file.name, true) }
                mine + (all - mine.toSet())
            }.getOrDefault(emptyList())
        }
    }
    val st = states ?: run { McNote(str("memcard.viewer.loading"), null, null); return }
    val manage = { com.armsx2.navigation.UiNavigator.openFrom(com.armsx2.navigation.AppRoute.SaveManager()) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 40.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (st.isEmpty()) item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
            Text(str("nexus.saves.statesEmpty"), style = TextStyle(fontFamily = NexusInter, fontSize = 12.sp, color = McInk2C))
        }
        items(st.size, key = { "st:" + st[it].absolutePath }) { i -> McStateTile(st[i], library, english) }
        item(key = "manage", span = { GridItemSpan(maxLineSpan) }) {
            Box(
                Modifier.padding(top = 4.dp).fillMaxWidth().height(50.dp).shadow(6.dp, RoundedCornerShape(25.dp)).clip(RoundedCornerShape(25.dp)).background(McKey)
                    .controllerFocusable("memcard.states.manage", RoundedCornerShape(25.dp), onConfirm = manage).clickable { manage() },
                contentAlignment = Alignment.Center,
            ) { Text(str("nexus.saves.manageStates"), style = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = McInkC)) }
        }
    }
}

@Composable
private fun McStateTile(file: java.io.File, library: Map<String, GameInfo>, english: Boolean) {
    val id = remember(file) { com.armsx2.ui.saves.SaveFileName.parse(file.name) }
    val openIt = { com.armsx2.navigation.UiNavigator.openFrom(com.armsx2.navigation.AppRoute.SaveManager(focusSerial = id?.serial)) }
    val image by produceState<android.graphics.Bitmap?>(null, file.absolutePath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = kr.co.iefriends.pcsx2.NativeApp.getSaveStateImage(file.absolutePath) ?: return@runCatching null
                if (bytes.isEmpty()) null else android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(14.dp)
    val game = id?.serial?.let { library[it] }
    Column(Modifier.clip(shape).background(McTileC).border(1.dp, McBlueC.copy(alpha = 0.14f), shape)
        .controllerFocusable("memcard.state.${file.name}", shape, onConfirm = openIt).clickable { openIt() }) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(McNightC)) {
            image?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(game?.displayTitle(english)?.takeIf { it.isNotBlank() } ?: file.name.substringBefore(" ("), maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.Medium, fontSize = 11.5.sp, color = McInkC))
            val whenText = mcWhen(file.lastModified())
            Text(if (id?.slot != null) str("memcard.state.slot").replace("{n}", (id.slot + 1).toString()).replace("{t}", whenText)
                else str("memcard.state.auto").replace("{t}", whenText), maxLines = 1,
                style = TextStyle(fontFamily = NexusInter, fontSize = 10.5.sp, color = McMuteC))
        }
    }
}

@Composable
private fun McNote(text: String, action: String?, onAction: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
        Text(text, style = TextStyle(fontFamily = NexusInter, fontSize = 13.sp, color = McInk2C))
        if (action != null && onAction != null) {
            Spacer(Modifier.height(12.dp))
            Text(action, style = TextStyle(fontFamily = NexusInter, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = McBlueC),
                modifier = Modifier.controllerFocusable("memcard.note.action", RoundedCornerShape(8.dp), onConfirm = onAction).clickable { onAction() }.padding(vertical = 6.dp))
        }
    }
}

/** The "more" menu under its key (editor .mmenu): new card, import, this card's backups, all cards. */
@Composable
private fun McMenu(onDismiss: () -> Unit, top: Float, onPick: (String) -> Unit) {
    val appear = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, androidx.compose.animation.core.tween(160)) }
    Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }) {
        val shape = RoundedCornerShape(18.dp)
        Column(
            Modifier.align(Alignment.TopEnd).offset(x = (-22).dp, y = (top + 68f).dp).width(220.dp)
                .graphicsLayer {
                    alpha = appear.value; translationY = -6.dp.toPx() * (1f - appear.value)
                    val s = 0.98f + 0.02f * appear.value; scaleX = s; scaleY = s
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f)
                }
                .shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.5f))
                .clip(shape).background(Color(0xF70C1730)).border(1.dp, McBlueC.copy(alpha = 0.18f), shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(6.dp),
        ) {
            for ((id, key) in listOf("new" to "memcard.menu.new", "import" to "memcard.menu.import", "backups" to "memcard.menu.backups", "all" to "memcard.allCards")) {
                Text(str(key), style = TextStyle(fontFamily = NexusInter, fontSize = 14.sp, color = McInkC),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .controllerFocusable("memcard.menu.$id", RoundedCornerShape(12.dp), onConfirm = { onPick(id) })
                        .clickable { onPick(id) }.padding(horizontal = 14.dp, vertical = 12.dp))
            }
        }
    }
}
