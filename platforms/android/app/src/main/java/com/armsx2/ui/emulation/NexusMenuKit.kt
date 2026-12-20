package com.armsx2.ui.emulation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.Thermals
import com.armsx2.ui.InGameOverlay
import kotlin.math.roundToInt

/**
 * Nexus2 in-game menu kit: the "PS2 clássico" palette (night blue, glass, blue accents, violet only as
 * a detail), a console-style switch and the status figures. Everything shown here is a real reading
 * taken when the menu opened; a figure with no reading is left out, never filled with a guess.
 */
internal object Nx {
    val Night = Color(0xFF050B1C)
    val Surface = Color(0xFF0C1730)
    /** The menu's accent: the running game's genre colour, or the Nexus2 blue. Read from state, so
     *  everything drawn with it follows when it is set. */
    val accent = androidx.compose.runtime.mutableStateOf(Color(0xFF8CC0FF))
    val Blue: Color get() = accent.value
    val BlueDeep = Color(0xFF7FB3FF)
    val Text = Color(0xFFEAF2FF)
    val Text2 = Color(0xFFA9BBDA)
    val Violet = Color(0xFF8257FF)
    /** The panel's glass over the blurred game. */
    val Glass = Color(0xFF0A1530).copy(alpha = 0.74f)
    /** The navigation column's slightly lighter glass. */
    val GlassHi = Color(0xFF16284D).copy(alpha = 0.55f)
    val Edge = Color.White.copy(alpha = 0.14f)
    val Hair = Color(0xFF7FB3FF).copy(alpha = 0.16f)
    /** The selected capsule. */
    val Capsule: Color get() = accent.value.copy(alpha = 0.16f)
    val CapsuleEdge: Color get() = accent.value.copy(alpha = 0.40f)
}

/** The night palette of the in-game menu in the interface blue, for the settings pages too. */
internal fun ColorScheme.nexusInGameScheme(): ColorScheme = nexusInGame(Color(0xFF8CC0FF))

/** The menu's colours: the app's own blues instead of the game's cover colour. */
internal fun ColorScheme.nexusInGame(accent: Color = Nx.Blue): ColorScheme = copy(
    primary = accent,
    onPrimary = Nx.Night,
    primaryContainer = androidx.compose.ui.graphics.lerp(Nx.Surface, accent, 0.30f),
    onPrimaryContainer = Nx.Text,
    secondary = accent,
    onSecondary = Nx.Night,
    secondaryContainer = Color(0xFF1F3762),
    onSecondaryContainer = Nx.Text,
    tertiary = Nx.Violet,
    background = Nx.Night,
    onBackground = Nx.Text,
    surface = Nx.Surface,
    onSurface = Nx.Text,
    surfaceVariant = Color(0xFF16264A),
    onSurfaceVariant = Nx.Text2,
    outline = Color(0xFF4A6694),
    outlineVariant = Color(0xFF263B63),
)

/** Console-style switch: a pill whose knob slides over with a soft spring; on = blue, off = glass. */
@Composable
internal fun NexusSwitch(checked: Boolean, enabled: Boolean = true) {
    val track by animateColorAsState(
        if (checked) Nx.Blue.copy(alpha = if (enabled) 0.92f else 0.4f) else Color.White.copy(alpha = 0.08f),
        tween(180), label = "nx-switch-track",
    )
    val knob by animateColorAsState(if (checked) Nx.Night else Nx.Text2.copy(alpha = if (enabled) 1f else 0.5f), tween(180), label = "nx-switch-knob")
    val x by animateDpAsState(if (checked) 20.dp else 2.dp, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "nx-switch-x")
    Box(
        Modifier.size(width = 42.dp, height = 24.dp).clip(CircleShape).background(track)
            .border(1.dp, if (checked) Color.Transparent else Color.White.copy(alpha = 0.20f), CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.offset(x = x).size(20.dp).clip(CircleShape).background(knob))
    }
}

/** The status strip: battery, temperature, FPS, CPU and GPU — each only when there is a reading. */
@Composable
internal fun NexusStatusStrip(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val (battery, charging) = com.armsx2.ui.common.batteryLevel()
    // One temperature read as the menu opens (file reads, off the main thread): the CPU's zone,
    // or the battery's when the CPU's cannot be read.
    val temp = remember { mutableFloatStateOf(Thermals.NONE) }
    LaunchedEffect(Unit) {
        temp.floatValue = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                Thermals.poll(context, 0L)
                Thermals.cpu.takeIf { it != Thermals.NONE } ?: Thermals.battery
            }.getOrDefault(Thermals.NONE)
        }
    }
    val fps = InGameOverlay.fpsAtOpen.floatValue
    val cpu = InGameOverlay.cpuAtOpen.floatValue
    val gpu = InGameOverlay.gpuAtOpen.floatValue
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (battery >= 0) Stat({ drawBattery(battery, charging) }, "$battery%")
        if (temp.floatValue != Thermals.NONE) Stat({ drawThermo(temp.floatValue) }, "${temp.floatValue.roundToInt()}°")
        if (fps > 0.5f) Stat(null, "${fps.roundToInt()}", unit = "FPS")
        if (cpu > 0.5f) Stat({ drawChip() }, "${cpu.roundToInt()}%")
        if (gpu > 0.5f) Stat({ drawGpu() }, "${gpu.roundToInt()}%")
    }
}

/**
 * Nexus2 (the approved editor's in-game menu, 20/12): the same readings as one quiet line under the game's name,
 * "58 FPS · bateria 82% · 41 °C · 23:10", each only when there is a reading.
 */
@Composable
internal fun NexusStatusLine(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val (battery, _) = com.armsx2.ui.common.batteryLevel()
    val temp = remember { mutableFloatStateOf(Thermals.NONE) }
    LaunchedEffect(Unit) {
        temp.floatValue = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                Thermals.poll(context, 0L)
                Thermals.cpu.takeIf { it != Thermals.NONE } ?: Thermals.battery
            }.getOrDefault(Thermals.NONE)
        }
    }
    val pattern = remember { if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a" }
    val fmt = remember(pattern) { java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()) }
    var now by remember { androidx.compose.runtime.mutableStateOf(fmt.format(java.util.Date())) }
    LaunchedEffect(fmt) { while (true) { now = fmt.format(java.util.Date()); kotlinx.coroutines.delay(10_000) } }
    val fps = InGameOverlay.fpsAtOpen.floatValue
    val batteryWord = com.armsx2.i18n.str("nexus.ingame.battery")
    val parts = buildList {
        if (fps > 0.5f) add("${fps.roundToInt()} FPS")
        if (battery >= 0) add("$batteryWord $battery%")
        if (temp.floatValue != Thermals.NONE) add("${temp.floatValue.roundToInt()} °C")
        add(now)
    }
    Text(
        parts.joinToString(" · "), modifier,
        fontFamily = com.armsx2.ui.nexus.Aj.Font, fontSize = 12.sp, color = com.armsx2.ui.nexus.Aj.Muted, maxLines = 1,
        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
    )
}

@Composable
private fun Stat(icon: (DrawScope.() -> Unit)?, value: String, unit: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Canvas(Modifier.size(width = 18.dp, height = 14.dp), onDraw = icon)
            Spacer(Modifier.width(5.dp))
        }
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Nx.Text, maxLines = 1)
        if (unit != null) {
            Spacer(Modifier.width(3.dp))
            Text(unit, fontSize = 9.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp, color = Nx.Text2, maxLines = 1)
        }
    }
}

private val IconLine = Color(0xFFA9BBDA)

/** Four segments filled in proportion to the real charge; blue, amber at 20% or less, green charging. */
private fun DrawScope.drawBattery(percent: Int, charging: Boolean) {
    val s = 1.2.dp.toPx()
    val capW = size.width * 0.09f
    val bodyW = size.width - capW - s
    val h = size.height * 0.78f
    val top = (size.height - h) / 2f
    drawRoundRect(IconLine, Offset(0f, top), Size(bodyW, h), CornerRadius(2.5.dp.toPx()), style = Stroke(s))
    drawRoundRect(IconLine, Offset(bodyW + s * 0.6f, top + h * 0.3f), Size(capW, h * 0.4f), CornerRadius(1.dp.toPx()))
    val fill = when {
        charging -> com.armsx2.ui.nexus.NexusColors.Ok
        percent <= 20 -> com.armsx2.ui.nexus.NexusColors.Warn
        else -> Nx.Blue
    }
    val pad = s + 1.dp.toPx()
    val gap = 1.dp.toPx()
    val segW = (bodyW - pad * 2 - gap * 3) / 4f
    val lit = ((percent.coerceIn(0, 100) + 24) / 25).coerceIn(0, 4)
    for (i in 0 until 4) {
        drawRoundRect(
            if (i < lit) fill else IconLine.copy(alpha = 0.18f),
            Offset(pad + i * (segW + gap), top + pad),
            Size(segW, h - pad * 2),
            CornerRadius(1.dp.toPx()),
        )
    }
}

/** Minimal thermometer: stem and bulb, the column filled by the reading (20–60 °C). */
private fun DrawScope.drawThermo(c: Float) {
    val s = 1.2.dp.toPx()
    val cx = size.width / 2f
    val r = size.height * 0.22f
    val stemW = r * 1.0f
    val bulbY = size.height - r - s
    drawRoundRect(IconLine, Offset(cx - stemW / 2, s), Size(stemW, bulbY - s), CornerRadius(stemW / 2), style = Stroke(s))
    drawCircle(IconLine, r, Offset(cx, bulbY), style = Stroke(s))
    val hot = c >= 45f
    val col = if (hot) com.armsx2.ui.nexus.NexusColors.Warn else Nx.Blue
    val frac = ((c - 20f) / 40f).coerceIn(0.1f, 1f)
    val colTop = bulbY - (bulbY - s * 2) * frac
    drawLine(col, Offset(cx, bulbY), Offset(cx, colTop), strokeWidth = stemW * 0.45f)
    drawCircle(col, r * 0.55f, Offset(cx, bulbY))
}

/** CPU: a chip with pins. */
private fun DrawScope.drawChip() {
    val s = 1.2.dp.toPx()
    val side = size.height * 0.62f
    val o = Offset((size.width - side) / 2f, (size.height - side) / 2f)
    drawRoundRect(IconLine, o, Size(side, side), CornerRadius(2.dp.toPx()), style = Stroke(s))
    drawRoundRect(Nx.Blue, o + Offset(side * 0.32f, side * 0.32f), Size(side * 0.36f, side * 0.36f), CornerRadius(1.dp.toPx()))
    val pin = (size.height - side) / 2f * 0.8f
    for (k in 1..3) {
        val p = side * k / 4f
        drawLine(IconLine, Offset(o.x + p, o.y), Offset(o.x + p, o.y - pin), s)
        drawLine(IconLine, Offset(o.x + p, o.y + side), Offset(o.x + p, o.y + side + pin), s)
        drawLine(IconLine, Offset(o.x, o.y + p), Offset(o.x - pin, o.y + p), s)
        drawLine(IconLine, Offset(o.x + side, o.y + p), Offset(o.x + side + pin, o.y + p), s)
    }
}

/** GPU: a card with its fan. */
private fun DrawScope.drawGpu() {
    val s = 1.2.dp.toPx()
    val h = size.height * 0.66f
    val top = (size.height - h) / 2f
    drawRoundRect(IconLine, Offset(s, top), Size(size.width - s * 2, h), CornerRadius(2.dp.toPx()), style = Stroke(s))
    drawCircle(Nx.Blue, h * 0.28f, Offset(size.width * 0.40f, top + h / 2f), style = Stroke(s))
    drawCircle(Nx.Blue, h * 0.08f, Offset(size.width * 0.40f, top + h / 2f))
    drawLine(IconLine, Offset(size.width * 0.72f, top + h * 0.3f), Offset(size.width * 0.72f, top + h * 0.7f), s)
    drawLine(IconLine, Offset(size.width * 0.84f, top + h * 0.3f), Offset(size.width * 0.84f, top + h * 0.7f), s)
}

/** The selected-item capsule used by the navigation and the option pickers. */
internal fun Modifier.nxCapsule(active: Boolean, shape: RoundedCornerShape = RoundedCornerShape(50)): Modifier =
    if (active) this.clip(shape).background(Nx.Capsule).border(1.dp, Nx.CapsuleEdge, shape) else this.clip(shape)

/** Small spaced label used over groups ("GRÁFICOS", "EM JOGO"). */
@Composable
internal fun NxLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier.padding(horizontal = 4.dp),
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 3.sp,
        color = Color(0xFF8FB6F0),
        maxLines = 1,
    )
}

