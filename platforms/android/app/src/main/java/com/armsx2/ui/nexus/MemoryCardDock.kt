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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * A PS2 memory card front-on: charcoal plastic with a lit bevel and the clipped corner, ridges on
 * its side, the dark label window ("MEMORY CARD", its capacity, a blue line), the gold contacts at
 * the end that goes in, and a sheen that moves with [light].
 */
fun DrawScope.drawRealCard(s: Size, light: Offset, capacity: String?, measurer: TextMeasurer?) {
    val w = s.width; val h = s.height; val r = w * 0.05f
    val body = Path().apply {
        moveTo(r, 0f); lineTo(w * 0.73f, 0f); lineTo(w, h * 0.17f); lineTo(w, h - r)
        quadraticTo(w, h, w - r, h); lineTo(r, h); quadraticTo(0f, h, 0f, h - r); lineTo(0f, r); quadraticTo(0f, 0f, r, 0f); close()
    }
    // Side thickness (seen because the card leans) and its shadow.
    translate(w * 0.05f, h * 0.035f) { drawPath(body, Color.Black.copy(alpha = 0.55f)) }
    translate(w * 0.025f, 0f) { drawPath(body, Brush.horizontalGradient(listOf(Color(0xFF2B303B), Color(0xFF0C0E13)))) }
    drawPath(body, Brush.linearGradient(listOf(Color(0xFF555B67), Color(0xFF2D3139), Color(0xFF17191E), Color(0xFF0C0D10)), end = Offset(w, h)))
    drawPath(body, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.6f)), end = Offset(w, h)), style = Stroke(w * 0.018f))
    // The corner's fold line.
    drawLine(Color.Black.copy(alpha = 0.35f), Offset(w * 0.73f, 0f), Offset(w * 0.73f, h * 0.13f), w * 0.01f)
    drawLine(Color.Black.copy(alpha = 0.35f), Offset(w * 0.77f, h * 0.17f), Offset(w, h * 0.17f), w * 0.01f)
    // Ridges along the right side.
    for (k in 0 until 6) {
        val y = h * (0.30f + k * 0.04f)
        drawLine(Color.Black.copy(alpha = 0.45f), Offset(w * 0.85f, y), Offset(w * 0.90f, y), w * 0.012f)
        drawLine(Color.White.copy(alpha = 0.10f), Offset(w * 0.85f, y + h * 0.01f), Offset(w * 0.90f, y + h * 0.01f), w * 0.008f)
    }
    // Label window.
    val lx = w * 0.14f; val ly = h * 0.13f; val lw = w * 0.62f; val lh = h * 0.44f
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF1C1F25), Color(0xFF0A0B0E)), startY = ly, endY = ly + lh),
        topLeft = Offset(lx, ly), size = Size(lw, lh), cornerRadius = CornerRadius(w * 0.04f))
    drawRoundRect(Color.Black.copy(alpha = 0.7f), topLeft = Offset(lx, ly), size = Size(lw, lh), cornerRadius = CornerRadius(w * 0.04f), style = Stroke(w * 0.012f))
    drawRoundRect(DockBlue.copy(alpha = 0.85f), topLeft = Offset(lx + lw * 0.08f, ly + lh * 0.10f), size = Size(lw * 0.84f, lh * 0.05f), cornerRadius = CornerRadius(lh * 0.03f))
    if (measurer != null && w > 30f) {
        val big = TextStyle(color = Color(0xFFD7E2F5), fontSize = (w * 0.075f / density).sp, fontWeight = FontWeight.SemiBold, letterSpacing = (w * 0.012f / density).sp)
        val small = TextStyle(color = DockBlue, fontSize = (w * 0.06f / density).sp, letterSpacing = (w * 0.008f / density).sp)
        listOf("MEMORY" to 0.38f, "CARD" to 0.58f).forEach { (t, fy) ->
            val m = measurer.measure(t, big)
            drawText(m, topLeft = Offset(lx + (lw - m.size.width) / 2, ly + lh * fy - m.size.height / 2))
        }
        capacity?.let { cap ->
            val m = measurer.measure(cap, small)
            drawText(m, topLeft = Offset(lx + (lw - m.size.width) / 2, ly + lh * 0.82f - m.size.height / 2))
        }
    }
    // Contacts at the end that goes into the slot.
    drawRoundRect(Color(0xFF07080A), topLeft = Offset(w * 0.11f, h * 0.80f), size = Size(w * 0.72f, h * 0.11f), cornerRadius = CornerRadius(w * 0.02f))
    for (k in 0 until 9) {
        drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF8A6A22), Color(0xFFF4D57E), Color(0xFF8A6A22))),
            topLeft = Offset(w * (0.135f + k * 0.075f), h * 0.82f), size = Size(w * 0.045f, h * 0.08f), cornerRadius = CornerRadius(w * 0.008f))
    }
    // Sheen: a soft light that slides with the phone's tilt, plus the fixed glare on the top-left.
    drawPath(body, Brush.radialGradient(
        listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
        center = Offset(w * (0.35f + light.x * 0.35f), h * (0.25f + light.y * 0.25f)), radius = w * 0.75f,
    ))
    val glare = Path().apply { moveTo(r, 0f); lineTo(w * 0.73f, 0f); lineTo(w * 0.80f, h * 0.07f); lineTo(0f, h * 0.55f); lineTo(0f, r); close() }
    drawPath(glare, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent), end = Offset(w * 0.5f, h * 0.4f)))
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
