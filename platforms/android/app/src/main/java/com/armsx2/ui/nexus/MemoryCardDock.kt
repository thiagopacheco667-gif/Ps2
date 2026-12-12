package com.armsx2.ui.nexus

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import kotlinx.coroutines.launch
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DockBlue = Color(0xFF8CC0FF)
private val DockInk = Color(0xFFEAF2FF)
private val LedGreen = Color(0xFF4BE37A)
private val LedOff = Color(0xFF1E232D)

/** One of the two memory card slots of the dock: whether a card is in it, and its capacity label. */
data class DockSlot(val present: Boolean, val capacity: String? = null)

/** How the slot lights read: both lit blue where a card is in (library), or only the selected one
 *  lit green (memory card screen, owner's choice 11/12). */
enum class DockLeds { Present, Selected }

/**
 * The memory card "drawer" (owner's design, 11/12): a piece of the console's front — matte black
 * plastic with the fine horizontal ridges, a bevelled top edge and a thick base — with the two card
 * slots cut into a recessed panel. Each slot is a dark opening flush with the panel; the card stands
 * in it, its lower half inside, leaning a little in 3D, breathing slowly, and the light on it follows
 * how the phone is held (the gravity sensor, only while this is on screen, at the UI rate).
 *
 * Everything is drawn here (no images), from the real state passed in: which slots hold a card and,
 * with [selected], which one is chosen.
 */
@Composable
fun MemoryCardDock(
    label: String,
    value: String,
    slots: List<DockSlot>,
    modifier: Modifier = Modifier,
    selected: Int? = null,
    leds: DockLeds = DockLeds.Present,
    showChevron: Boolean = true,
    onSlot: ((Int) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val light by rememberTiltLight()
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .drawBehind { drawDockBase(size, light) }
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .drawBehind { drawDockFace(size, light) },
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockIcon()
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(label.uppercase(), fontSize = 9.sp, letterSpacing = 3.sp, color = DockBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = DockInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                Modifier.fillMaxHeight().drawBehind { drawRecess(size) }.padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                slots.take(2).forEachIndexed { i, s ->
                    DockSlotView(
                        slot = s,
                        index = i,
                        selected = selected == i,
                        ledOn = when (leds) {
                            DockLeds.Present -> s.present
                            DockLeds.Selected -> selected == i && s.present
                        },
                        ledColor = if (leds == DockLeds.Selected) LedGreen else DockBlue,
                        light = light,
                        onClick = onSlot?.let { f -> { f(i) } },
                    )
                }
            }
            if (showChevron) Text("›", fontSize = 20.sp, color = DockBlue.copy(alpha = 0.8f), modifier = Modifier.padding(start = 6.dp))
        }
    }
}

@Composable
private fun DockIcon() {
    Canvas(Modifier.size(38.dp)) {
        val r = CornerRadius(12.dp.toPx())
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF1B212C), Color(0xFF0B0E14))), cornerRadius = r)
        drawRoundRect(Color.Black.copy(alpha = 0.6f), cornerRadius = r, style = Stroke(1.dp.toPx()))
        drawRoundRect(Color.White.copy(alpha = 0.12f), topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
            size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()), cornerRadius = r, style = Stroke(0.6.dp.toPx()))
        // A small card glyph, lit blue.
        val w = size.width; val h = size.height
        val glyph = Path().apply {
            moveTo(w * 0.32f, h * 0.22f); lineTo(w * 0.58f, h * 0.22f); lineTo(w * 0.70f, h * 0.34f)
            lineTo(w * 0.70f, h * 0.80f); lineTo(w * 0.32f, h * 0.80f); close()
        }
        drawPath(glyph, DockBlue, style = Stroke(1.6.dp.toPx()))
        drawRect(DockBlue, topLeft = Offset(w * 0.40f, h * 0.33f), size = Size(w * 0.20f, h * 0.15f), style = Stroke(1.2.dp.toPx()))
        for (k in 0 until 4) drawLine(DockBlue, Offset(w * (0.38f + k * 0.08f), h * 0.66f), Offset(w * (0.38f + k * 0.08f), h * 0.74f), 1.2.dp.toPx())
    }
}

@Composable
private fun DockSlotView(
    slot: DockSlot,
    index: Int,
    selected: Boolean,
    ledOn: Boolean,
    ledColor: Color,
    light: Offset,
    onClick: (() -> Unit)?,
) {
    val measurer = rememberTextMeasurer()
    // Held down: the card rises out of its slot; let go: it drops back (owner's request, 11/12).
    var pressed by remember { mutableStateOf(false) }
    // Out of the slot a little when chosen, a little more while pressed; back with a small bounce.
    val lift by animateFloatAsState(
        when { pressed -> 0.16f; selected -> 0.07f; else -> 0f },
        spring(dampingRatio = 0.45f, stiffness = 260f), label = "dock-lift",
    )
    val breathe = rememberInfiniteTransition(label = "dock-breathe")
    val bob by breathe.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2000 + index * 350, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "dock-bob",
    )
    val led by breathe.animateFloat(
        1f, 0.65f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "dock-led",
    )
    val turn by animateFloatAsState(if (pressed) -26f else if (selected) -18f else -14f, tween(260), label = "dock-turn")
    Box(
        Modifier.width(66.dp).fillMaxHeight()
            .pointerInput(onClick) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick?.invoke() },
                )
            },
    ) {
        // The opening, the glow round a chosen slot, the light.
        Canvas(Modifier.fillMaxSize()) {
            val holeH = 12.dp.toPx(); val holeTop = size.height - 13.dp.toPx() - holeH
            if (selected) {
                drawRoundRect(
                    Brush.radialGradient(listOf(DockBlue.copy(alpha = 0.26f), Color.Transparent), center = Offset(size.width / 2, size.height * 0.6f), radius = size.width),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                )
                drawRoundRect(DockBlue.copy(alpha = 0.75f), topLeft = Offset(-3.dp.toPx(), 0f),
                    size = Size(size.width + 6.dp.toPx(), size.height), cornerRadius = CornerRadius(12.dp.toPx()), style = Stroke(1.5.dp.toPx()))
            }
            // Flush opening: dark well, shadow under its top edge, a faint highlight on its lower lip.
            drawRoundRect(Brush.verticalGradient(listOf(Color.Black, Color(0xFF020304), Color(0xFF0A0D12)), startY = holeTop, endY = holeTop + holeH),
                topLeft = Offset(2.dp.toPx(), holeTop), size = Size(size.width - 4.dp.toPx(), holeH), cornerRadius = CornerRadius(3.dp.toPx()))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF05070A), Color(0xFF3A4352), Color(0xFF6A7488)), startY = holeTop - 2.dp.toPx(), endY = holeTop + holeH + 2.dp.toPx()),
                topLeft = Offset(1.dp.toPx(), holeTop - 1.5.dp.toPx()), size = Size(size.width - 2.dp.toPx(), holeH + 3.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx()), style = Stroke(1.2.dp.toPx()))
            drawLine(Color.Black.copy(alpha = 0.9f), Offset(3.dp.toPx(), holeTop - 0.5f), Offset(size.width - 3.dp.toPx(), holeTop - 0.5f), 1.dp.toPx())
            drawLine(Color.White.copy(alpha = 0.14f), Offset(3.dp.toPx(), holeTop + holeH + 0.8f), Offset(size.width - 3.dp.toPx(), holeTop + holeH + 0.8f), 1.dp.toPx())
            // The slot's light.
            val c = Offset(size.width / 2, size.height - 4.dp.toPx())
            if (ledOn) {
                // Halo on the plastic, glow, then a lens with a hot centre.
                drawOval(Brush.radialGradient(listOf(ledColor.copy(alpha = 0.40f * led), Color.Transparent), center = c, radius = 20.dp.toPx()),
                    topLeft = Offset(c.x - 20.dp.toPx(), c.y - 7.dp.toPx()), size = Size(40.dp.toPx(), 14.dp.toPx()))
                drawCircle(Brush.radialGradient(listOf(ledColor.copy(alpha = 0.55f * led), Color.Transparent), center = c, radius = 9.dp.toPx()), 9.dp.toPx(), c)
                drawCircle(Brush.radialGradient(listOf(Color.White, ledColor, ledColor.copy(alpha = 0.7f)), center = Offset(c.x - 1f, c.y - 1f), radius = 3.5.dp.toPx()), 3.5.dp.toPx(), c)
            } else {
                drawCircle(LedOff, 3.dp.toPx(), c)
                drawCircle(Color.Black.copy(alpha = 0.6f), 3.dp.toPx(), c, style = Stroke(0.8.dp.toPx()))
            }
        }
        if (slot.present) {
            // The card: clipped at the middle of the opening, so its lower part is inside the slot.
            Box(
                Modifier.fillMaxSize().drawWithContent {
                    val holeMid = size.height - 13.dp.toPx() - 6.dp.toPx()
                    clipRect(top = -size.height, bottom = holeMid) { this@drawWithContent.drawContent() }
                },
            ) {
                Canvas(
                    Modifier.fillMaxSize().graphicsLayer {
                        rotationY = turn + light.x * 6f
                        rotationX = 6f - light.y * 4f
                        cameraDistance = 10f * density
                        translationY = -(lift * size.height) - bob * 2.dp.toPx()
                    },
                ) {
                    val cw = size.width * 0.60f
                    val ch = cw / 0.78f
                    val holeMid = size.height - 19.dp.toPx()
                    // Its bottom sits a third of its height inside the slot.
                    translate(left = (size.width - cw) / 2, top = holeMid - ch * 0.70f) {
                        drawRealCard(Size(cw, ch), light, slot.capacity, measurer)
                    }
                }
            }
        }
    }
}

/**
 * A PS2 memory card front-on, close to the original (owner's request, 12/12: "less futuristic"):
 * matte black plastic with the clipped top-right corner and a faint lit edge, the slightly recessed
 * label with "PS2", "MEMORY CARD" and its capacity in grey, and the horizontal grip ridges on the
 * lower half. [light] only moves a soft sheen.
 */
fun DrawScope.drawRealCard(s: Size, light: Offset, capacity: String?, measurer: TextMeasurer?) {
    val w = s.width; val h = s.height
    val x = { v: Float -> v / 70f * w }
    val y = { v: Float -> v / 100f * h }
    val body = Path().apply {
        moveTo(x(4f), y(2f)); lineTo(x(56f), y(2f)); lineTo(x(66f), y(12f)); lineTo(x(66f), y(96f))
        quadraticTo(x(66f), y(98f), x(64f), y(98f)); lineTo(x(4f), y(98f)); quadraticTo(x(2f), y(98f), x(2f), y(96f))
        lineTo(x(2f), y(4f)); quadraticTo(x(2f), y(2f), x(4f), y(2f)); close()
    }
    translate(w * 0.03f, h * 0.025f) { drawPath(body, Color.Black.copy(alpha = 0.5f)) }
    drawPath(body, Brush.linearGradient(listOf(Color(0xFF2A2B2F), Color(0xFF18191C), Color(0xFF0E0F11)), end = Offset(w, h)))
    drawPath(body, Color(0xFF3A3B40), style = Stroke(w * 0.014f))
    drawLine(Color.White.copy(alpha = 0.18f), Offset(x(4.5f), y(3f)), Offset(x(55.5f), y(3f)), w * 0.014f)
    // The label, a little recessed.
    val lx = x(8f); val ly = y(10f); val lw = x(50f); val lh = y(40f)
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF1F2023), Color(0xFF141517)), startY = ly, endY = ly + lh),
        topLeft = Offset(lx, ly), size = Size(lw, lh), cornerRadius = CornerRadius(x(2f)))
    drawRoundRect(Color(0xFF0A0A0C), topLeft = Offset(lx, ly), size = Size(lw, lh), cornerRadius = CornerRadius(x(2f)), style = Stroke(w * 0.012f))
    if (measurer != null && w > 26f) {
        fun label(t: String, cy: Float, size: Float, color: Color, weight: FontWeight, italic: Boolean = false) {
            val st = TextStyle(color = color, fontSize = (x(size) / density).sp, fontWeight = weight, letterSpacing = (x(size * 0.15f) / density).sp,
                fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else null)
            val m = measurer.measure(t, st)
            drawText(m, topLeft = Offset(x(33f) - m.size.width / 2f, y(cy) - m.size.height / 2f))
        }
        label("PS2", 24f, 7.2f, Color(0xFFC8CBD2), FontWeight.Bold, italic = true)
        label("MEMORY CARD", 35f, 4.6f, Color(0xFF9EA3AD), FontWeight.SemiBold)
        capacity?.let { label("(" + it.replace(" ", "") + ")", 43f, 4f, Color(0xFF7F8590), FontWeight.Normal) }
    }
    // Grip ridges.
    for (q in 0 until 8) {
        val ry = y(60f + q * 3.6f)
        drawRoundRect(Color(0xFF0B0B0D), topLeft = Offset(x(10f), ry), size = Size(x(46f), y(1.4f)), cornerRadius = CornerRadius(y(0.7f)))
        drawRect(Color.White.copy(alpha = 0.07f), topLeft = Offset(x(10f), ry + y(1.4f)), size = Size(x(46f), y(0.6f)))
    }
    // A soft sheen that moves with the phone's tilt.
    drawPath(body, Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
        center = Offset(w * (0.35f + light.x * 0.3f), h * (0.25f + light.y * 0.2f)), radius = w * 0.8f))
}

/** The dock's thick base under the face, and its shadow. */
private fun DrawScope.drawDockBase(s: Size, light: Offset) {
    val r = CornerRadius(20.dp.toPx())
    drawRoundRect(Color.Black.copy(alpha = 0.45f), topLeft = Offset(0f, 10.dp.toPx()), size = s, cornerRadius = r)
    drawRoundRect(Color(0xFF04060A), topLeft = Offset(0f, 5.dp.toPx()), size = s, cornerRadius = r)
    drawRoundRect(DockBlue.copy(alpha = 0.08f), topLeft = Offset(0f, 6.dp.toPx()), size = s, cornerRadius = r, style = Stroke(1.dp.toPx()))
}

/** The face: matte plastic, fine horizontal ridges, lit bevel on top, a light that follows the tilt. */
private fun DrawScope.drawDockFace(s: Size, light: Offset) {
    val r = CornerRadius(20.dp.toPx())
    drawRect(Brush.radialGradient(listOf(Color(0xFF2A3140), Color(0xFF151A23), Color(0xFF0A0D13)),
        center = Offset(s.width * 0.2f, 0f), radius = s.width * 1.1f))
    val step = 4.dp.toPx(); var y = 0f
    while (y < s.height) {
        drawLine(Color.White.copy(alpha = 0.045f), Offset(0f, y), Offset(s.width, y), 1f)
        drawLine(Color.Black.copy(alpha = 0.28f), Offset(0f, y + 1f), Offset(s.width, y + 1f), 1f)
        y += step
    }
    drawRect(Brush.horizontalGradient(0f to Color.White.copy(alpha = 0.05f), 0.08f to Color.Transparent, 0.92f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.35f)))
    drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.16f), 0.03f to Color.White.copy(alpha = 0.04f), 0.06f to Color.Transparent, 0.9f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f)))
    // Brushed-metal strip along the top edge.
    drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.3f to Color(0xFFC9D6EE).copy(alpha = 0.35f), 0.5f to Color.White.copy(alpha = 0.45f), 0.7f to Color(0xFFC9D6EE).copy(alpha = 0.35f), 1f to Color.Transparent),
        topLeft = Offset(14.dp.toPx(), 0f), size = Size(s.width - 28.dp.toPx(), 1.5.dp.toPx()))
    // Moving light.
    drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
        center = Offset(s.width * (0.5f + light.x * 0.5f), s.height * (0.2f + light.y * 0.6f)), radius = s.width * 0.45f))
    drawRoundRect(Color.Black.copy(alpha = 0.6f), size = s, cornerRadius = r, style = Stroke(1.dp.toPx()))
    drawRoundRect(DockBlue.copy(alpha = 0.10f), topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
        size = Size(s.width - 2.dp.toPx(), s.height - 2.dp.toPx()), cornerRadius = r, style = Stroke(1.dp.toPx()))
}

/** The recessed panel the slots are cut into. */
private fun DrawScope.drawRecess(s: Size) {
    val r = CornerRadius(12.dp.toPx())
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF07090D), Color(0xFF0E121A), Color(0xFF141925))), cornerRadius = r)
    drawRoundRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.95f), 0.12f to Color.Transparent), cornerRadius = r)
    drawRoundRect(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.6f), 0.06f to Color.Transparent, 0.94f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f)), cornerRadius = r)
    drawLine(Color.White.copy(alpha = 0.07f), Offset(r.x, s.height - 0.5f), Offset(s.width - r.x, s.height - 0.5f), 1f)
    // The frame round the recess: dark where the panel steps down, lit on the lower lip.
    drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color(0xFF96A5BE).copy(alpha = 0.22f))), cornerRadius = r, style = Stroke(1.dp.toPx()))
}

/**
 * How the phone is held, as a light position: x, y in -1..1 (0,0 = upright and level). From the
 * gravity sensor (or the accelerometer), at the UI rate, only while the caller is on screen; smoothed
 * so the light glides. (0,0) when the phone has neither sensor.
 */
@Composable
fun rememberTiltLight(): State<Offset> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var sx = 0f; var sy = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                // Portrait: x tilts left/right, y is ~9.8 upright; lean back/forward moves z.
                val tx = (-e.values[0] / 6f).coerceIn(-1f, 1f)
                val ty = ((e.values[2] - 4f) / 6f).coerceIn(-1f, 1f)
                sx += (tx - sx) * 0.15f; sy += (ty - sy) * 0.15f
                val now = Offset(sx, sy)
                if ((now - state.value).getDistance() > 0.01f) state.value = now
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        if (sensor != null) sm?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }
    return state
}

/** A capacity label for a card from its file: "8 MB" for an image, "PASTA" for a folder card. */
fun memoryCardCapacity(file: java.io.File): String =
    if (file.isDirectory) com.armsx2.i18n.I18n.get("memcard.type.folder").uppercase()
    else ((file.length() + 512 * 1024) / (1024 * 1024)).coerceAtLeast(1).let { "$it MB" }

/**
 * The library's memory card panel (owner's PS2-classic design, 12/12): two PS2 8 MB cards side by
 * side, leaning a little, the count and capacity, and "Gerenciar". Each card rises on its own while
 * held and drops back when let go (the same lift as the drawer); a tap anywhere opens the manager.
 */
@Composable
fun MemoryCardStrip(
    title: String,
    detail: String,
    manage: String,
    slots: List<DockSlot>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val light by rememberTiltLight()
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.02f))))
            .drawBehind { drawRoundRect(DockBlue.copy(alpha = 0.22f), cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(1.dp.toPx())) }
            .clickable { onClick() }
            .padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val measurer = rememberTextMeasurer()
        Box(Modifier.width(88.dp).fillMaxHeight()) {
            slots.take(2).forEachIndexed { i, s ->
                StripCard(i, s, light, measurer, Modifier.align(Alignment.BottomStart).padding(start = (4 + i * 34).dp, bottom = 6.dp), onClick)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = DockInk, maxLines = 1)
            Text(detail, fontSize = 12.sp, color = Color(0xFFA9BBDA), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("$manage ›", fontSize = 12.sp, color = DockBlue, maxLines = 1)
    }
}

@Composable
private fun StripCard(index: Int, slot: DockSlot, light: Offset, measurer: TextMeasurer, modifier: Modifier, onTap: () -> Unit) {
    var held by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(if (held) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 260f), label = "strip-lift")
    val lean = if (index == 0) -8f else 6f
    Canvas(
        modifier.width(40.dp).height(52.dp)
            .graphicsLayer {
                rotationZ = lean * (1f - lift * 0.6f)
                translationY = -lift * 14.dp.toPx()
                scaleX = 1f + lift * 0.08f; scaleY = 1f + lift * 0.08f
                alpha = if (slot.present) 1f else 0.35f
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { held = true; tryAwaitRelease(); held = false },
                    onTap = { onTap() },
                )
            },
    ) {
        translate(left = 0f, top = 0f) {
            drawRealCard(Size(size.width, size.width / 0.78f), light, slot.capacity, measurer)
        }
    }
}

/**
 * The library's memory card piece as the PS2's own front (owner's choice "2", 12/12): the console's
 * dark horizontal bands, the slot numbers 1 and 2, the two openings with the 3D cards in them and a
 * small light under each, and only a discreet printed "MEMORY CARD" on the left. The lights stay
 * off; holding a card lifts it out of its slot and lights only its own LED, in green, until it is
 * let go (owner, 12/12). A tap opens the manager.
 */
@Composable
fun Ps2FrontDock(slots: List<DockSlot>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (MemoryCard3DAvailable) { Ps2FrontDock3D(slots, modifier, onClick); return }
    val light by rememberTiltLight()
    val measurer = rememberTextMeasurer()
    val held = remember { mutableStateListOf(false, false) }
    val lift0 by animateFloatAsState(if (held[0]) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 260f), label = "lift0")
    val lift1 by animateFloatAsState(if (held[1]) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 260f), label = "lift1")
    val lifts = listOf(lift0, lift1)
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.clip(RoundedCornerShape(10.dp))
            .drawBehind {
                drawRect(Color(0xFF16171A))
                val band = 10.dp.toPx(); var yy = 0f
                while (yy < size.height) {
                    drawRect(Color(0xFF2B2C30), topLeft = Offset(0f, yy), size = Size(size.width, 1f))
                    drawRect(Color(0xFF0B0B0D), topLeft = Offset(0f, yy + band - 2f), size = Size(size.width, 1f))
                    drawRect(Color(0xFF1E1F23), topLeft = Offset(0f, yy + band - 1f), size = Size(size.width, 1f))
                    yy += band
                }
                drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.06f), Color.Transparent),
                    center = Offset(size.width * (0.5f + light.x * 0.4f), size.height * 0.3f), radius = size.width * 0.5f))
            }
            .clickable { onClick() },
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val slotW = 86.dp; val endPad = 10.dp
        val frameTop = maxHeight * 0.53f; val frameH = 16.dp
        Text("MEMORY CARD", fontSize = 8.sp, letterSpacing = 2.sp, color = Color(0xFF7F8590),
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 14.dp))
        // The cards, in one 3D view that ends at the middle of the openings (so their lower part is
        // inside the console). Under the frames, which are drawn over them.
        val viewH = frameTop + frameH / 2
        with(density) {
            val cardH = 46.dp.toPx()
            val poses = (0..1).map { i ->
                val cx = (maxWidth - endPad - slotW * (2 - i) + slotW / 2).toPx()
                val present = slots.getOrNull(i)?.present == true
                CardPose(cx = cx, cy = viewH.toPx() - cardH * 0.12f + if (present) 0f else cardH * 2f, height = cardH,
                    yaw = -0.22f, pitch = 0.10f, lift = lifts[i] * 16.dp.toPx())
            }
            MemoryCards3D(poses, Modifier.fillMaxWidth().height(viewH)) {}
        }
        Row(Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = endPad)) {
            slots.take(2).forEachIndexed { i, s ->
                FrontSlot(i, s, light, measurer, held[i], lifts[i], onHold = { held[i] = it }, onTap = onClick)
            }
        }
    }
}

@Composable
private fun FrontSlot(index: Int, slot: DockSlot, light: Offset, measurer: TextMeasurer, held: Boolean, lift: Float,
                      onHold: (Boolean) -> Unit, onTap: () -> Unit) {
    val glow by animateFloatAsState(if (held && slot.present) 1f else 0f, tween(180), label = "led")
    val draw3D = MemoryCard3DAvailable
    Canvas(
        Modifier.width(86.dp).fillMaxHeight()
            .pointerInput(Unit) {
                detectTapGestures(onPress = { onHold(true); tryAwaitRelease(); onHold(false) }, onTap = { onTap() })
            },
    ) {
        val frameTop = size.height * 0.53f; val frameH = 16.dp.toPx()
        val fx = 4.dp.toPx(); val fw = size.width - 8.dp.toPx()
        // Without 3D (a device where it cannot start) the card is drawn here, as before.
        if (slot.present && !draw3D) {
            val cw = 34.dp.toPx(); val ch = cw / 0.70f
            val top = frameTop + frameH / 2f - ch * 0.62f - lift * 16.dp.toPx()
            clipRect(bottom = frameTop + frameH / 2f) {
                translate(left = (size.width - cw) / 2f, top = top) { drawRealCard(Size(cw, ch), light, slot.capacity, measurer) }
            }
        }
        // The opening's frame and the dark slot.
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF2E2F34), Color(0xFF1A1B1F)), startY = frameTop, endY = frameTop + frameH),
            topLeft = Offset(fx, frameTop), size = Size(fw, frameH), cornerRadius = CornerRadius(3.dp.toPx()))
        drawRoundRect(Color(0xFF050506), topLeft = Offset(fx, frameTop), size = Size(fw, frameH), cornerRadius = CornerRadius(3.dp.toPx()), style = Stroke(1f))
        drawRoundRect(Color(0xFF050506), topLeft = Offset(fx + 6.dp.toPx(), frameTop + 4.dp.toPx()), size = Size(fw - 12.dp.toPx(), frameH - 8.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx()))
        drawLine(Color.White.copy(alpha = 0.08f), Offset(fx + 2f, frameTop + frameH + 0.5f), Offset(fx + fw - 2f, frameTop + frameH + 0.5f), 1f)
        // The slot's number, printed at its top left.
        val n = measurer.measure("${index + 1}", TextStyle(color = Color(0xFFAEB3BD), fontSize = 10.sp))
        drawText(n, topLeft = Offset(fx + 4.dp.toPx(), frameTop - n.size.height - 1.dp.toPx()))
        // The small light under it: a dark lens, green only while this card is held.
        val c = Offset(size.width / 2f, frameTop + frameH + 8.dp.toPx())
        drawOval(Color(0xFF0B0D10), topLeft = Offset(c.x - 4.5.dp.toPx(), c.y - 3.dp.toPx()), size = Size(9.dp.toPx(), 6.dp.toPx()))
        if (glow > 0.01f) drawCircle(Brush.radialGradient(listOf(LedGreen.copy(alpha = 0.40f * glow), Color.Transparent), center = c, radius = 9.dp.toPx()), 9.dp.toPx(), c)
        drawCircle(androidx.compose.ui.graphics.lerp(Color(0xFF16231B), LedGreen, glow), 2.dp.toPx(), c)
        drawCircle(Color.White.copy(alpha = 0.18f + 0.2f * glow), 0.7.dp.toPx(), Offset(c.x - 0.7.dp.toPx(), c.y - 0.7.dp.toPx()))
    }
}


/**
 * The same strip as a real 3D model (owner's choice, 12/12): the console front with depth and the
 * cards lying in their openings. Holding a card slides it out a little and lights only its LED in
 * green (a soft glow drawn over the model's own light); letting go puts it back. A tap opens the
 * manager.
 */
@Composable
private fun Ps2FrontDock3D(slots: List<DockSlot>, modifier: Modifier, onClick: () -> Unit) {
    val held = remember { mutableStateListOf(false, false) }
    val present = listOf(slots.getOrNull(0)?.present == true, slots.getOrNull(1)?.present == true)
    val p0 by animateFloatAsState(if (held[0] && present[0]) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 320f), label = "pull0")
    val p1 by animateFloatAsState(if (held[1] && present[1]) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 320f), label = "pull1")
    // No frame or panel round it: the console stands on the page, with a soft shadow under it.
    Box(modifier.drawBehind {
        val c = Offset(size.width / 2f, size.height * 0.86f)
        val r = size.width * 0.46f
        scale(1f, 0.16f, pivot = c) {
            drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), center = c, radius = r), r, c)
        }
    }) {
        Ps2Front3D(FrontState(present, listOf(p0, p1)), Modifier.fillMaxSize())
        Canvas(
            Modifier.fillMaxSize().pointerInput(present) {
                detectTapGestures(
                    onPress = { at ->
                        // The card under the finger: the nearer of the two openings, if close enough.
                        val w = size.width.toFloat(); val h = size.height.toFloat()
                        val xs = (0..1).map { FrontCamera.project(FrontCamera.slotX[it], FrontCamera.SLOT_Y, 0.01f, w, h).x }
                        val i = xs.indices.minByOrNull { kotlin.math.abs(xs[it] - at.x) } ?: -1
                        val hit = i >= 0 && kotlin.math.abs(xs[i] - at.x) < w * 0.16f
                        if (hit) held[i] = true
                        tryAwaitRelease()
                        if (hit) held[i] = false
                    },
                    onTap = { onClick() },
                )
            },
        ) {
            listOf(p0, p1).forEachIndexed { i, on ->
                if (on < 0.02f) return@forEachIndexed
                val l = FrontCamera.led(i)
                val c = FrontCamera.project(l[0], l[1], l[2], size.width, size.height)
                drawCircle(Brush.radialGradient(listOf(LedGreen.copy(alpha = 0.45f * on), Color.Transparent), center = c, radius = 10.dp.toPx()), 10.dp.toPx(), c)
                drawCircle(LedGreen.copy(alpha = on), 1.6.dp.toPx(), c)
            }
        }
    }
}

/**
 * The top of the Memory Card screen (owner's layout, 12/12, editor GMEJAw14EH8gaXCxoTXT2K): the PS2
 * front in 3D with the two cards in their openings. A tap on a card shows that card's contents (a
 * thin blue line under its port marks it — never a light); holding it slides it out and lights only
 * its LED in green until it is let go.
 */
@Composable
fun Ps2FrontPicker(present: List<Boolean>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val held = remember { mutableStateListOf(false, false) }
    val p0 by animateFloatAsState(if (held[0] && present.getOrElse(0) { false }) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 320f), label = "pick-pull0")
    val p1 by animateFloatAsState(if (held[1] && present.getOrElse(1) { false }) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 320f), label = "pick-pull1")
    Box(modifier.drawBehind {
        // A soft blue glow behind the console (contrast against the night blue) and its shadow.
        drawRect(Brush.radialGradient(listOf(Color(0xFF7FB3FF).copy(alpha = 0.14f), Color.Transparent),
            center = Offset(size.width / 2f, size.height * 0.45f), radius = size.width * 0.55f))
    }) {
        Ps2Front3D(FrontState(listOf(present.getOrElse(0) { false }, present.getOrElse(1) { false }), listOf(p0, p1)), Modifier.fillMaxSize())
        Canvas(
            Modifier.fillMaxSize().pointerInput(present) {
                detectTapGestures(
                    onPress = { at ->
                        val w = size.width.toFloat(); val h = size.height.toFloat()
                        val xs = (0..1).map { FrontCamera.project(FrontCamera.slotX[it], FrontCamera.SLOT_Y, 0.01f, w, h).x }
                        val i = xs.indices.minByOrNull { kotlin.math.abs(xs[it] - at.x) } ?: -1
                        val hit = i >= 0 && kotlin.math.abs(xs[i] - at.x) < w * 0.2f
                        if (hit) held[i] = true
                        tryAwaitRelease()
                        if (hit) held[i] = false
                    },
                    onTap = { at ->
                        val w = size.width.toFloat(); val h = size.height.toFloat()
                        val xs = (0..1).map { FrontCamera.project(FrontCamera.slotX[it], FrontCamera.SLOT_Y, 0.01f, w, h).x }
                        xs.indices.minByOrNull { kotlin.math.abs(xs[it] - at.x) }?.let(onSelect)
                    },
                )
            },
        ) {
            listOf(p0, p1).forEachIndexed { i, on ->
                if (on < 0.02f) return@forEachIndexed
                val l = FrontCamera.led(i)
                val c = FrontCamera.project(l[0], l[1], l[2], size.width, size.height)
                drawCircle(Brush.radialGradient(listOf(LedGreen.copy(alpha = 0.45f * on), Color.Transparent), center = c, radius = 9.dp.toPx()), 9.dp.toPx(), c)
                drawCircle(LedGreen.copy(alpha = on), 1.5.dp.toPx(), c)
            }
            val u = FrontCamera.underPort(selected.coerceIn(0, 1))
            val c = FrontCamera.project(u[0], u[1], u[2], size.width, size.height)
            drawLine(Color(0xFF8CC0FF).copy(alpha = 0.85f), Offset(c.x - 16.dp.toPx(), c.y + 6.dp.toPx()), Offset(c.x + 16.dp.toPx(), c.y + 6.dp.toPx()),
                2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

/**
 * The library's slim memory card "shelf" (owner's layout, 12/12): the two slots at the end of the
 * collection's title, each a fine outline with its number, a small original-style PS2 card standing
 * in it and a little light — blue while a card is in, green while it is held (the card rises). A tap
 * opens the Memory Card screen.
 */
@Composable
fun MemoryCardShelfSlots(slots: List<DockSlot>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    // Both slots in one recessed glass bay, same size and spacing (owner, 12/12: "bem organizado").
    Row(
        modifier.onGloballyPositioned { ShelfBay.rect = it.boundsInWindow() }
            .clip(RoundedCornerShape(12.dp)).background(Color(0xFF02060F).copy(alpha = 0.45f))
            .border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.16f), RoundedCornerShape(12.dp)).padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        (0..1).forEach { i ->
            val present = slots.getOrNull(i)?.present == true
            var held by remember { mutableStateOf(false) }
            val lift by animateFloatAsState(if (held && present) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 300f), label = "shelf-lift$i")
            Canvas(
                Modifier.width(52.dp).height(44.dp).pointerInput(present) {
                    detectTapGestures(onPress = { held = true; tryAwaitRelease(); held = false }, onTap = { ShelfBay.tappedAt = System.currentTimeMillis(); onClick() })
                },
            ) {
                val bezH = 22.dp.toPx(); val bezTop = size.height - bezH
                val lipY = size.height - 16.dp.toPx()
                // Glass bezel with the dark opening the card goes into.
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF8CC0FF).copy(alpha = 0.16f), Color(0xFF0C1730).copy(alpha = 0.7f)), startY = bezTop, endY = size.height),
                    topLeft = Offset(0f, bezTop), size = Size(size.width, bezH), cornerRadius = CornerRadius(8.dp.toPx()))
                drawRoundRect(Color(0xFF8CC0FF).copy(alpha = 0.3f), topLeft = Offset(0f, bezTop), size = Size(size.width, bezH),
                    cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(1.dp.toPx()))
                drawRoundRect(Color(0xFF02060F), topLeft = Offset(6.dp.toPx(), size.height - 15.dp.toPx()), size = Size(size.width - 12.dp.toPx(), 7.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()))
                // The card, cut at the lip: only its top shows, as if it were inside the console.
                if (present) {
                    val cw = 34.dp.toPx(); val ch = cw * 40f / 42f
                    clipRect(bottom = lipY) {
                        translate(left = (size.width - cw) / 2f, top = lipY - ch * 0.62f - lift * 6.dp.toPx()) { drawMiniPs2Card(Size(cw, ch), measurer) }
                    }
                }
                // The lip over the card's foot.
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFBEDCFF).copy(alpha = 0.55f), Color(0xFF3C5A8C).copy(alpha = 0.6f)), startY = lipY - 1.dp.toPx(), endY = lipY + 2.dp.toPx()),
                    topLeft = Offset(4.dp.toPx(), lipY - 1.dp.toPx()), size = Size(size.width - 8.dp.toPx(), 3.dp.toPx()), cornerRadius = CornerRadius(1.5.dp.toPx()))
                val n = measurer.measure("${i + 1}", TextStyle(color = Color(0xFFA9BBDA), fontSize = 8.sp, fontWeight = FontWeight.SemiBold))
                drawText(n, topLeft = Offset(7.dp.toPx(), size.height - n.size.height - 1.dp.toPx()))
                val led = Offset(size.width - 9.dp.toPx(), size.height - 6.dp.toPx())
                val col = when { !present -> Color(0xFF1A2A44); lift > 0.05f -> LedGreen; else -> Color(0xFF7FB3FF) }
                if (present) drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.6f), Color.Transparent), center = led, radius = 5.dp.toPx()), 5.dp.toPx(), led)
                drawCircle(col, 2.dp.toPx(), led)
            }
        }
    }
}

/** Where the library's slot bay was on screen when it was tapped: the stage grows it into the 3D slots. */
object ShelfBay {
    var rect: androidx.compose.ui.geometry.Rect? = null
    var tappedAt = 0L
}

/**
 * "Inside the PS2" (owner's flow, 12/12; corrected after the design review, editor T9k4pQDQDfbfVCkB5h7m2i):
 * the Memory Card screen opens on the whole PS2 front in 3D, centred. Coming from the library, the
 * shelf's slot bay grows from where it was into the console's slots (~450 ms), then the 3D takes its
 * place — one continuous move. Under each slot: the card's name, free space and last save, with a soft
 * blue pulse showing where to tap. Tapping a card slides it out (green LED), then [onPick] opens it.
 */
@Composable
/** What the stage's panel shows for one card (built by the Memory Card screen from the real card). */
class StageCardInfo(
    val title: String,
    val freeText: String,
    val used: Float?,
    val lastTitle: String?,
    val lastWhen: String?,
    val lastGame: com.armsx2.GameInfo?,
)

/** The two numbers at the top of the stage: free space on both cards and how many saves there are. */
class StageTotals(val free: String, val saves: Int)

@Composable
fun Ps2FrontStage(
    present: List<Boolean>,
    cards: List<StageCardInfo?>,
    totals: StageTotals?,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val now = remember { System.currentTimeMillis() }
    val from = remember { ShelfBay.rect.takeIf { now - ShelfBay.tappedAt < 3000 }.also { ShelfBay.tappedAt = 0L } }
    val grow = remember { androidx.compose.animation.core.Animatable(if (from != null) 0f else 1f) }
    val labelsIn = remember { androidx.compose.animation.core.Animatable(0f) }
    val out = remember { listOf(androidx.compose.animation.core.Animatable(0f), androidx.compose.animation.core.Animatable(0f)) }
    val held = remember { mutableStateListOf(false, false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var picking by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val pick: (Int) -> Unit = { i ->
        if (!picking && grow.value >= 1f && present.getOrElse(i) { false }) {
            picking = true
            scope.launch {
                out[i].animateTo(1f, tween(480, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                onPick(i)
            }
        }
    }
    val measurer = rememberTextMeasurer()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        grow.animateTo(1f, tween(450, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)))
        labelsIn.animateTo(1f, tween(320))
    }
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "stage-pulse").animateFloat(
        0.35f, 0.9f, androidx.compose.animation.core.infiniteRepeatable(tween(800), androidx.compose.animation.core.RepeatMode.Reverse), label = "stage-pulse-a")
    val p0 by animateFloatAsState(if (held[0] && present.getOrElse(0) { false }) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 320f), label = "stage-pull0")
    val p1 by animateFloatAsState(if (held[1] && present.getOrElse(1) { false }) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 320f), label = "stage-pull1")
    val night = Color(0xFF050B1C)
    Box(
        modifier
            .onGloballyPositioned { origin = it.positionInWindow(); boxSize = it.size }
            .drawBehind {
                // A soft blue "floor" under the console.
                val f = FrontCamera.project(0f, -0.028f, 0.01f, size.width, size.height, stage = true)
                scale(1f, 0.14f, pivot = f) {
                    drawCircle(Brush.radialGradient(listOf(Color(0xFF7FB3FF).copy(alpha = 0.22f), Color.Transparent), center = f, radius = size.width * 0.55f), size.width * 0.55f, f)
                }
            }
            .drawWithContent {
                drawContent()
                // Darkened edges, so the stage is never a flat empty field.
                drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Transparent, night.copy(alpha = 0.75f)),
                    center = Offset(size.width / 2f, size.height * 0.42f), radius = size.maxDimension * 0.7f))
            },
    ) {
        Ps2Front3D(
            FrontState(listOf(present.getOrElse(0) { false }, present.getOrElse(1) { false }), listOf(p0, p1),
                out = listOf(out[0].value, out[1].value), stage = true, fly = 1f),
            Modifier.fillMaxSize().graphicsLayer { alpha = ((grow.value - 0.85f) / 0.15f).coerceIn(0f, 1f) },
        )
        Canvas(
            Modifier.fillMaxSize().pointerInput(present) {
                fun nearest(x: Float, y: Float): Int {
                    val w = size.width.toFloat(); val h = size.height.toFloat()
                    val pts = (0..1).map { FrontCamera.project(FrontCamera.slotX[it], FrontCamera.SLOT_Y, 0.01f, w, h, stage = true) }
                    val d = pts.map { kotlin.math.hypot(it.x - x, (it.y - y) * 0.6f) }
                    val i = if (d[0] <= d[1]) 0 else 1
                    return if (d[i] < w * 0.22f && present.getOrElse(i) { false }) i else -1
                }
                detectTapGestures(
                    onPress = { at ->
                        val i = if (picking || grow.value < 1f) -1 else nearest(at.x, at.y)
                        if (i >= 0) held[i] = true
                        tryAwaitRelease()
                        if (i >= 0) held[i] = false
                    },
                    onTap = { at ->
                        val i = if (picking || grow.value < 1f) -1 else nearest(at.x, at.y)
                        if (i >= 0) pick(i)
                    },
                )
            },
        ) {
            val w = size.width; val h = size.height
            // The bay from the library, growing into the console's slots.
            if (from != null && grow.value < 1f) {
                val a = FrontCamera.project(-0.021f, -0.002f, 0.002f, w, h, stage = true)
                val b = FrontCamera.project(0.085f, -0.0105f, 0.002f, w, h, stage = true)
                val to = androidx.compose.ui.geometry.Rect(a.x, minOf(a.y, b.y) - 14.dp.toPx(), b.x, maxOf(a.y, b.y) + 14.dp.toPx())
                val f0 = from.translate(-origin.x, -origin.y)
                val t = grow.value
                val r = androidx.compose.ui.geometry.Rect(
                    f0.left + (to.left - f0.left) * t, f0.top + (to.top - f0.top) * t,
                    f0.right + (to.right - f0.right) * t, f0.bottom + (to.bottom - f0.bottom) * t)
                val fade = 1f - ((t - 0.85f) / 0.15f).coerceIn(0f, 1f)
                drawRoundRect(Color(0xFF02060F).copy(alpha = 0.6f * fade), topLeft = r.topLeft, size = r.size, cornerRadius = CornerRadius(12.dp.toPx()))
                drawRoundRect(Color(0xFF8CC0FF).copy(alpha = 0.35f * fade), topLeft = r.topLeft, size = r.size, cornerRadius = CornerRadius(12.dp.toPx()), style = Stroke(1.dp.toPx()))
                val pad = r.width * 0.04f; val gap = r.width * 0.04f; val sw = (r.width - pad * 2 - gap) / 2f
                for (k in 0..1) {
                    val x = r.left + pad + k * (sw + gap)
                    drawRoundRect(Color(0xFF8CC0FF).copy(alpha = 0.18f * fade), topLeft = Offset(x, r.top + r.height * 0.45f), size = Size(sw, r.height * 0.45f), cornerRadius = CornerRadius(8.dp.toPx()))
                    drawRoundRect(Color(0xFF02060F).copy(alpha = fade), topLeft = Offset(x + sw * 0.1f, r.top + r.height * 0.6f), size = Size(sw * 0.8f, r.height * 0.14f), cornerRadius = CornerRadius(2.dp.toPx()))
                    drawRoundRect(Color(0xFF17181C).copy(alpha = fade), topLeft = Offset(x + sw * 0.22f, r.top + r.height * 0.12f), size = Size(sw * 0.56f, r.height * 0.48f), cornerRadius = CornerRadius(2.dp.toPx()))
                }
            }
            val shown = labelsIn.value * (if (picking) 0f else 1f)
            (0..1).forEach { i ->
                val q = FrontCamera.project(FrontCamera.slotX[i], FrontCamera.SLOT_Y, 0.01f, w, h, stage = true)
                // A thin elbow line from the slot down to its panel (owner's layout, 12/12; no glow).
                if (shown > 0.01f && cards.getOrNull(i) != null) {
                    val base = FrontCamera.project(0f, -0.03f, 0.002f, w, h, stage = true).y + 44.dp.toPx()
                    val colW = (w - 10.dp.toPx()) / 2f
                    val cx = if (i == 0) colW / 2f else w - colW / 2f
                    val y0 = q.y + 10.dp.toPx(); val ym = base - 16.dp.toPx()
                    val line = Color(0xFF8CC0FF).copy(alpha = 0.6f * shown)
                    drawCircle(Color(0xFF8CC0FF).copy(alpha = shown), 2.5.dp.toPx(), Offset(q.x, y0))
                    drawLine(line, Offset(q.x, y0), Offset(q.x, ym), 1.dp.toPx())
                    drawLine(line, Offset(q.x, ym), Offset(cx, ym), 1.dp.toPx())
                    drawLine(line, Offset(cx, ym), Offset(cx, base), 1.dp.toPx())
                }
                val on = maxOf(listOf(p0, p1)[i], out[i].value)
                if (on > 0.02f) {
                    val l = FrontCamera.led(i)
                    val c = FrontCamera.project(l[0], l[1], l[2], w, h, stage = true)
                    drawCircle(Brush.radialGradient(listOf(LedGreen.copy(alpha = 0.45f * on), Color.Transparent), center = c, radius = 12.dp.toPx()), 12.dp.toPx(), c)
                    drawCircle(LedGreen.copy(alpha = on), 2.dp.toPx(), c)
                }
            }
        }
        // The panel (owner's choice, editor TXjsye594my9ZtcwSWw5kF, design A): the totals on top, and under
        // the console one glass panel per card, joined to its slot. A panel opens its card, like the card.
        val alphaIn = labelsIn.value * (if (picking) 0f else 1f)
        if (totals != null) Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).graphicsLayer { alpha = alphaIn },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StageStat(com.armsx2.i18n.str("memcard.stage.totalFree"), totals.free, com.armsx2.i18n.str("memcard.stage.onBoth"), Modifier.weight(1f))
            StageStat(com.armsx2.i18n.str("memcard.stage.saves"), totals.saves.toString(), com.armsx2.i18n.str("memcard.stage.inCards"), Modifier.weight(1f))
        }
        if (boxSize.height > 0) {
            val baseY = FrontCamera.project(0f, -0.03f, 0.002f, boxSize.width.toFloat(), boxSize.height.toFloat(), stage = true).y +
                with(androidx.compose.ui.platform.LocalDensity.current) { 44.dp.toPx() }
            Row(
                Modifier.fillMaxWidth().offset { androidx.compose.ui.unit.IntOffset(0, baseY.toInt()) }.graphicsLayer { alpha = alphaIn },
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                (0..1).forEach { i ->
                    val c = cards.getOrNull(i)
                    if (c == null) Spacer(Modifier.weight(1f)) else StagePanel(i, c, Modifier.weight(1f)) { pick(i) }
                }
            }
        }
    }
}

@Composable
private fun StageStat(label: String, value: String, sub: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF7FB3FF).copy(alpha = 0.12f), Color(0xFF0C1730).copy(alpha = 0.6f))))
            .border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.24f), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(label.uppercase(), fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8CC0FF), maxLines = 1)
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraLight, color = Color(0xFFEAF2FF), maxLines = 1)
        Text(sub, fontSize = 11.sp, color = Color(0xFFA9BBDA), maxLines = 1)
    }
}

@Composable
private fun StagePanel(i: Int, c: StageCardInfo, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF7FB3FF).copy(alpha = 0.12f), Color(0xFF0C1730).copy(alpha = 0.6f))))
            .border(1.dp, Color(0xFF8CC0FF).copy(alpha = 0.24f), shape)
            .clickable { onClick() }.padding(12.dp),
    ) {
        Text(com.armsx2.i18n.str("memcard.slotN").format(i + 1).uppercase(), fontSize = 9.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8CC0FF))
        Text(c.title, fontSize = 15.sp, fontWeight = FontWeight.Light, letterSpacing = 0.5.sp, color = Color(0xFFEAF2FF), maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.08f))) {
            c.used?.let { u -> Box(Modifier.fillMaxWidth(u.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(50)).background(Color(0xFF7FB3FF))) }
        }
        Text(c.freeText, fontSize = 11.sp, color = Color(0xFFA9BBDA), maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        if (c.lastTitle != null) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(30.dp).height(42.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF050B1C)), contentAlignment = Alignment.Center) {
                if (c.lastGame != null) com.armsx2.ui.common.GameCoverArt(c.lastGame, Modifier.fillMaxSize(), whole = true)
                else Text("PS2", fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFA9BBDA))
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(c.lastTitle, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color(0xFFEAF2FF), maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (c.lastWhen != null) Text(c.lastWhen, fontSize = 11.sp, color = Color(0xFFA9BBDA), maxLines = 1)
            }
        }
    }
}

/** A small PS2 memory card in the original's look: black body, chamfered corner, ridges, the label. */
private fun DrawScope.drawMiniPs2Card(s: Size, measurer: TextMeasurer) {
    val x = { v: Float -> v / 42f * s.width }; val y = { v: Float -> v / 40f * s.height }
    val body = Path().apply { moveTo(x(1f), y(1f)); lineTo(x(35f), y(1f)); lineTo(x(41f), y(7f)); lineTo(x(41f), y(40f)); lineTo(x(1f), y(40f)); close() }
    drawPath(body, Color(0xFF17181C))
    drawPath(body, Color(0xFF3A3C44), style = Stroke(1f))
    drawLine(Color.White.copy(alpha = 0.18f), Offset(x(2f), y(2f)), Offset(x(34.5f), y(2f)), 1f)
    for (i in 0 until 4) drawRoundRect(Color(0xFF2C2E35), topLeft = Offset(x(9f), y(4f + i * 2.6f)), size = Size(x(24f), y(1.1f)), cornerRadius = CornerRadius(1f))
    drawRoundRect(Color(0xFF0F1013), topLeft = Offset(x(6f), y(16f)), size = Size(x(30f), y(24f)), cornerRadius = CornerRadius(2f))
    val t = measurer.measure("PS2", TextStyle(color = Color(0xFFD8DAE0), fontSize = (s.height * 0.2f / density).sp,
        fontWeight = FontWeight.ExtraBold, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
    drawText(t, topLeft = Offset((s.width - t.size.width) / 2f, y(18f)))
}
