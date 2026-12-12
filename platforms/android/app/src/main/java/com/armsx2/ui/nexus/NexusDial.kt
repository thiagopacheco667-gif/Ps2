package com.armsx2.ui.nexus

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Nexus2's Home clock (owner's choice in the clock editor JphUEhiigajRJ2K59AeJXx, 12/12): the off-centre
 * dial "fiel à referência", Noite theme. A squircle body with a soft drop shadow and a lit top bevel; the
 * pivot at 25 % so only the arc of 1–5 h shows (bars R58–67 with a lit core, minute ticks, small rotated
 * numerals); faint spokes, a crosshair and a whisper of sunburst; raised chips with the digital time and
 * the date (the date rolls at midnight); rod hands with a luminous inlay and soft cast shadows; a violet
 * hairline second hand that ticks with a spring; a glass light that follows the phone's tilt; the bars
 * breathe slowly.
 *
 * Runs only while composed (the Home on screen): the frame loop stops with the composition, and the tilt
 * sensor is registered only then. Time and tilt are read in the draw phase, so nothing recomposes.
 */
@Composable
fun NexusDial(size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val tilt = remember { FloatArray(4) } // target x, y, smoothed x, y
    LaunchedEffect(Unit) {
        while (true) withFrameMillis {
            now = System.currentTimeMillis()
            tilt[2] += (tilt[0] - tilt[2]) * 0.08f
            tilt[3] += (tilt[1] - tilt[3]) * 0.08f
        }
    }
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                // Gravity across the screen: left/right tilt moves the light sideways, forward/back up/down.
                tilt[0] = (-e.values[0] / 4.5f).coerceIn(-1f, 1f)
                tilt[1] = ((e.values[1] - 6.5f) / 4.5f).coerceIn(-1f, 1f)
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (sensor != null) sm?.registerListener(l, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(l) }
    }
    val tm = rememberTextMeasurer(cacheSize = 32)
    val label = remember(now / 60_000L) {
        java.text.SimpleDateFormat("HH:mm, EEEE, d 'de' MMMM", java.util.Locale.getDefault()).format(java.util.Date(now))
    }
    Canvas(modifier.size(size).semantics { contentDescription = label }) {
        drawDial(now, tilt[2], tilt[3], tm)
    }
}

private object T {
    val f0 = Color(0xFF132A55); val f1 = Color(0xFF0A1838)
    val bar = Color(0xFF8CC0FF); val core = Color(0xFFEAF2FF)
    val tick = Color(0xFFEAF2FF).copy(alpha = 0.28f); val num = Color(0xFFEAF2FF).copy(alpha = 0.55f)
    val spoke = Color(0xFF8CC0FF).copy(alpha = 0.06f)
    val h0 = Color(0xFF2A4478); val h1 = Color(0xFF16264A)
    val chip = Color(0xFF8CC0FF).copy(alpha = 0.06f); val chipT = Color(0xFFEAF2FF); val chipD = Color(0xFF6E82A8)
    val sec = Color(0xFFA88BFF); val violet = Color(0xFF8257FF)
}

private val DAYS = arrayOf("DOM", "SEG", "TER", "QUA", "QUI", "SEX", "SÁB")
private val MONTHS = arrayOf("JAN", "FEV", "MAR", "ABR", "MAI", "JUN", "JUL", "AGO", "SET", "OUT", "NOV", "DEZ")

/** Superellipse (n = 4.5): continuous-curve corners, like the reference's squircle. */
private fun squircle(x: Float, y: Float, w: Float, h: Float, n: Float = 4.5f): Path {
    val p = Path(); val a = w / 2f; val b = h / 2f; val cx = x + a; val cy = y + b
    for (i in 0..96) {
        val t = i / 96f * 2f * PI.toFloat()
        val ct = cos(t); val st = sin(t)
        val px = cx + a * sign(ct) * abs(ct).pow(2f / n)
        val py = cy + b * sign(st) * abs(st).pow(2f / n)
        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
    }
    p.close(); return p
}

/** A line with a framework shadow/glow layer (setShadowLayer) — hardware-accelerated on API 28+. */
private fun DrawScope.glowLine(a: Offset, b: Offset, color: Color, width: Float, glow: Color, blur: Float, dx: Float = 0f, dy: Float = 0f) {
    drawIntoCanvas { c ->
        val p = Paint().apply { this.color = color; strokeWidth = width; strokeCap = StrokeCap.Round }
        p.asFrameworkPaint().setShadowLayer(blur, dx, dy, glow.toArgb())
        c.drawLine(a, b, p)
    }
}

/** A soft shadow line: two passes (a wide faint one and a core), no mask filter needed. */
private fun DrawScope.blurLine(a: Offset, b: Offset, color: Color, width: Float, blur: Float) {
    drawLine(color.copy(alpha = color.alpha * 0.45f), a, b, width + blur * 2f, StrokeCap.Round)
    drawLine(color.copy(alpha = color.alpha * 0.6f), a, b, width, StrokeCap.Round)
}

private fun DrawScope.text(tm: TextMeasurer, s: String, x: Float, cy: Float, sizePx: Float, color: Color, weight: FontWeight, mono: Boolean, center: Boolean = false, alpha: Float = 1f) {
    val style = TextStyle(color = color, fontSize = (sizePx / density).sp, fontWeight = weight, fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default)
    val r = tm.measure(s, style)
    val left = if (center) x - r.size.width / 2f else x
    drawText(r, topLeft = Offset(left, cy - r.size.height / 2f), alpha = alpha)
}

private fun DrawScope.drawDial(now: Long, tx: Float, ty: Float, tm: TextMeasurer) {
    val U = size.minDimension / 100f
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val hh = cal.get(Calendar.HOUR_OF_DAY); val m = cal.get(Calendar.MINUTE); val s = cal.get(Calendar.SECOND); val ms = cal.get(Calendar.MILLISECOND)
    val P = Offset(25 * U, 50 * U)
    fun pol(r: Float, a: Float) = Offset(P.x + r * U * cos(a), P.y + r * U * sin(a))
    val body = squircle(1.5f * U, 1.5f * U, 97 * U, 97 * U)

    // Body with a big soft drop shadow.
    drawIntoCanvas { c ->
        val p = Paint().apply { color = T.f1 }
        p.asFrameworkPaint().setShadowLayer(6 * U, 0f, 3 * U, Color.Black.copy(alpha = 0.55f).toArgb())
        c.drawPath(body, p)
    }
    drawPath(body, Brush.verticalGradient(listOf(T.f0, T.f1)))

    clipPath(body) {
        // Crosshair, 12 faint spokes and a whisper of sunburst.
        drawLine(T.spoke, Offset(0f, P.y), Offset(size.width, P.y), 0.3f * U)
        drawLine(T.spoke, Offset(P.x, 0f), Offset(P.x, size.height), 0.3f * U)
        for (h in 0 until 12) {
            val a = h * PI.toFloat() / 6f
            drawLine(T.spoke, P, Offset(P.x + 150 * U * cos(a), P.y + 150 * U * sin(a)), 0.3f * U)
        }
        for (i in 0 until 180) {
            val a = i * PI.toFloat() / 90f
            drawLine(Color(0xFF8CC0FF).copy(alpha = 0.02f), P, Offset(P.x + 160 * U * cos(a), P.y + 160 * U * sin(a)), 0.5f * U)
        }
        // Minute ticks.
        for (i in 0 until 60) {
            if (i % 5 == 0) continue
            val a = i * PI.toFloat() / 30f - PI.toFloat() / 2f
            drawLine(T.tick, pol(58.5f, a), pol(61f, a), 0.35f * U, StrokeCap.Round)
        }
        // Hour bars with a slow luminous breath, their lit core, and the numerals outside.
        val pulse = 0.8f + 0.2f * sin(now / 1000f * PI.toFloat() / 2f)
        for (h in 0 until 12) {
            val a = h * PI.toFloat() / 6f - PI.toFloat() / 2f
            val p1 = pol(58f, a); val p2 = pol(67f, a)
            glowLine(p1, p2, T.bar, 1.3f * U, Color(0xFF8CC0FF).copy(alpha = 0.7f), 2f * U * pulse)
            drawLine(T.core.copy(alpha = 0.85f * pulse), p1, p2, 0.45f * U, StrokeCap.Round)
            val np = pol(70.5f, a)
            rotate(h * 30f, np) { text(tm, if (h == 0) "12" else "$h", np.x, np.y, 3.8f * U, T.num, FontWeight.Light, mono = false, center = true) }
        }

        // Raised chips: digital time (hour dim, minute bright, violet dot) and the date (rolls at midnight).
        fun chip(x: Float, y: Float, w: Float, h: Float) {
            drawIntoCanvas { c ->
                val p = Paint().apply { color = Color(0xFF13274F) }
                p.asFrameworkPaint().setShadowLayer(2 * U, 0f, 0.8f * U, Color.Black.copy(alpha = 0.35f).toArgb())
                c.drawRoundRect(x * U, y * U, (x + w) * U, (y + h) * U, h / 2 * U, h / 2 * U, p)
            }
            drawRoundRect(T.chip, Offset(x * U, y * U), Size(w * U, h * U), CornerRadius(h / 2 * U))
            drawRoundRect(Color(0xFFEAF2FF).copy(alpha = 0.08f), Offset(x * U, y * U), Size(w * U, h * U), CornerRadius(h / 2 * U), style = Stroke(0.25f * U))
        }
        chip(8f, 9f, 27f, 11f)
        text(tm, "%02d".format(hh), 11 * U, 14.6f * U, 6 * U, T.chipD, FontWeight.Medium, mono = true)
        text(tm, "%02d".format(m), 20 * U, 14.6f * U, 6 * U, T.chipT, FontWeight.Bold, mono = true)
        drawCircle(T.violet, 1f * U, Offset(32 * U, 14.5f * U))
        chip(8f, 80f, 36f, 11f)
        val day = "${DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]} ${"%02d".format(cal.get(Calendar.DAY_OF_MONTH))}"
        val sinceMidnight = (hh * 3600 + m * 60 + s) * 1000L + ms
        clipPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(8 * U, 80 * U, 44 * U, 91 * U, CornerRadius(5.5f * U))) }) {
            if (sinceMidnight < 700) {
                val e = 1f - (1f - sinceMidnight / 700f).pow(3)
                val prev = Calendar.getInstance().apply { timeInMillis = now - 86_400_000L }
                val pday = "${DAYS[prev.get(Calendar.DAY_OF_WEEK) - 1]} ${"%02d".format(prev.get(Calendar.DAY_OF_MONTH))}"
                text(tm, pday, 11.5f * U, (85.6f - 9 * e) * U, 4.6f * U, T.chipT, FontWeight.SemiBold, mono = false, alpha = 1f - e)
                text(tm, day, 11.5f * U, (94.6f - 9 * e) * U, 4.6f * U, T.chipT, FontWeight.SemiBold, mono = false, alpha = e)
            } else {
                text(tm, day, 11.5f * U, 85.6f * U, 4.6f * U, T.chipT, FontWeight.SemiBold, mono = false)
            }
        }
        text(tm, MONTHS[cal.get(Calendar.MONTH)], 31 * U, 85.6f * U, 3.6f * U, T.chipD, FontWeight.Normal, mono = true)

        // Hands: rods with a luminous inlay and soft cast shadows.
        val mf = m + s / 60f
        rod(P, ((hh % 12) + mf / 60f) * 30f, 26f, 2.4f, U, 0.50f, 0.90f)
        rod(P, mf * 6f, 48f, 2.0f, U, 0.52f, 0.93f)
        // Seconds: violet hairline that ticks with a spring (mechanical feel).
        val x = ms / 1000f
        val sa = ((s - 1) + (1f - exp(-x * 22f) * cos(x * 30f))) * 6f
        rotate(sa, P) {
            glowLine(Offset(P.x, P.y + 10 * U), Offset(P.x, P.y - 62 * U), T.sec, 0.35f * U, T.sec, 0.8f * U)
        }
        // Cap.
        drawIntoCanvas { c ->
            val p = Paint().apply { color = T.h1 }
            p.asFrameworkPaint().setShadowLayer(1.5f * U, 0f, 1.2f * U, Color.Black.copy(alpha = 0.4f).toArgb())
            c.drawCircle(P, 3.6f * U, p)
        }
        drawCircle(Brush.verticalGradient(listOf(T.h0, T.h1), startY = P.y - 3.6f * U, endY = P.y + 3.6f * U), 3.6f * U, P)
        drawArc(Color(0xFFEAF2FF).copy(alpha = 0.25f), 198f, 144f, false, Offset(P.x - 3.45f * U, P.y - 3.45f * U), Size(6.9f * U, 6.9f * U), style = Stroke(0.3f * U))
        drawCircle(T.violet, 0.9f * U, P)

        // Glass: a soft light that follows the phone's tilt.
        val g = Offset((50 + tx * 30) * U, (50 + ty * 30) * U)
        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), center = g, radius = 45 * U))
    }
    // Bevel: lit top edge, darker bottom edge.
    val bevel = squircle(1.7f * U, 1.7f * U, 96.6f * U, 96.6f * U)
    drawPath(
        bevel,
        Brush.verticalGradient(0f to Color(0xFFEAF2FF).copy(alpha = 0.18f), 0.35f to Color.Transparent, 0.75f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.3f)),
        style = Stroke(0.6f * U),
    )
}

/** A rod hand: rounded body with a cross gradient, a lit inlay (with a bright core) and a soft shadow. */
private fun DrawScope.rod(P: Offset, deg: Float, len: Float, w: Float, U: Float, i0: Float, i1: Float) {
    translate(0.6f * U, 1.2f * U) {
        rotate(deg, P) { blurLine(Offset(P.x, P.y + 4 * U), Offset(P.x, P.y - len * U), Color.Black.copy(alpha = 0.4f), w * U, 1.5f * U) }
    }
    rotate(deg, P) {
        drawLine(
            Brush.horizontalGradient(listOf(T.h0, T.h1), startX = P.x - w * U, endX = P.x + w * U),
            Offset(P.x, P.y + 4 * U), Offset(P.x, P.y - len * U), w * U, StrokeCap.Round,
        )
        val a = Offset(P.x, P.y - len * i0 * U); val b = Offset(P.x, P.y - len * i1 * U)
        glowLine(a, b, T.bar, 0.85f * U, Color(0xFF8CC0FF).copy(alpha = 0.8f), 1.5f * U)
        drawLine(T.core, a, b, 0.3f * U, StrokeCap.Round)
    }
}
