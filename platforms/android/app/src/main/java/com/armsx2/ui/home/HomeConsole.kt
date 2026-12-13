package com.armsx2.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.GameInfo
import com.armsx2.PlayTime
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.navigation.AppRoute
import com.armsx2.navigation.MainTab
import com.armsx2.navigation.UiNavigator
import com.armsx2.runtime.MainActivityRuntime
import com.armsx2.ui.common.GameCoverArt
import com.armsx2.ui.common.padFocusRing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * The Home's "Estante + Console" (owner's approval in editor XyVsJeS9Q2GgoRSsQJvzpV, 13/12, after the two
 * designers' review of the whole screen): a shelf of PS2 cases under a lamp on the top half, the front of a
 * console on the bottom half. The case in the middle of the shelf is "the inserted game": the backdrop, the
 * disc, the name and the button all show it. All sizes are the editor's (443 dp wide phone) times k.
 */

private val Ink = Color(0xFFEAF2FF)
private val Blue = Color(0xFF8CC0FF)
private val Grey = Color(0xFFA9BBDA)
private val Dim = Color(0xFF7686A6)

/** "SUA ESTANTE · 9 jogos · 14 h jogadas" in a glass plaque, with five tiny cases at the right. Real data. */
@Composable
internal fun ShelfPlaque(games: List<GameInfo>, k: Float, modifier: Modifier = Modifier) {
    PlayTime.revision.value
    val totalSeconds = remember(games, PlayTime.revision.value) {
        games.mapNotNull { it.serial }.distinct().sumOf { PlayTime.playedSeconds(it) }
    }
    val shape = RoundedCornerShape(20.dp * k)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 20.dp * k).height(88.dp * k).clip(shape)
            .background(Brush.verticalGradient(listOf(Blue.copy(alpha = 0.10f), Color(0xFF0C1730).copy(alpha = 0.55f))))
            .border(1.dp, Blue.copy(alpha = 0.16f), shape)
            .padding(horizontal = 18.dp * k),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(str("nexus.home.shelf").uppercase(), fontSize = (10 * k).sp, letterSpacing = (2.2 * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFF7FB3FF), maxLines = 1)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(str("nexus.home.library.count").replace("{n}", games.size.toString()), fontSize = (24 * k).sp, fontWeight = FontWeight.Light, letterSpacing = (1 * k).sp, color = Ink, maxLines = 1)
                if (totalSeconds > 0) Text(
                    "  ·  " + str("nexus.home.played").replace("{time}", PlayTime.formatPlayed(totalSeconds)),
                    fontSize = (14 * k).sp, color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 3.dp * k),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp * k)) {
            for (g in games.take(5)) {
                Box(Modifier.width(20.dp * k).height(28.dp * k).shadow(3.dp, RoundedCornerShape(2.dp)).clip(RoundedCornerShape(2.dp))) {
                    GameCoverArt(g, Modifier.fillMaxSize(), whole = false)
                }
            }
        }
    }
}

/**
 * The shelf lamp: a small fixture under the plaque with a lit bar, a beam that widens down to the centre
 * case and a pool of light on the glass floor. [beamTo] is how far down (in this box) the beam reaches.
 */
@Composable
internal fun ShelfLamp(k: Float, beamTo: Dp, modifier: Modifier = Modifier) {
    // A soft, atmospheric light (owner, 13/12: the flat cone looked too simple): the beam and its glow are
    // blurred into haze, a few motes of dust float in it, the pool on the floor is wide and soft. Static —
    // drawn once, no animation.
    // Alive (owner, 13/12): the light breathes slowly (7 s). The fog and the dust are drawn over the cases by [ShelfAir].
    val time = androidx.compose.animation.core.rememberInfiniteTransition(label = "lamp")
    val breath = time.animateFloat(0.82f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(3500, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "breath")
    Box(modifier) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = breath.value }.blur(26.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)) {
            val cx = size.width / 2f
            val src = 6.dp.toPx() * k
            val bottom = beamTo.toPx().coerceAtMost(size.height)
            val beam = Path().apply {
                moveTo(cx - 34.dp.toPx() * k, src); lineTo(cx + 34.dp.toPx() * k, src)
                lineTo(cx + 170.dp.toPx() * k, bottom); lineTo(cx - 170.dp.toPx() * k, bottom); close()
            }
            drawPath(beam, Brush.verticalGradient(
                0f to Color(0xFFD6E8FF).copy(alpha = 0.30f), 0.45f to Color(0xFFA8CCFF).copy(alpha = 0.13f), 1f to Color(0xFF8CC0FF).copy(alpha = 0.04f),
                startY = src, endY = bottom,
            ))
            // A wider, fainter haze around the beam.
            drawOval(Brush.radialGradient(listOf(Color(0xFF9CC4FF).copy(alpha = 0.10f), Color.Transparent), center = Offset(cx, (src + bottom) / 2f), radius = 220.dp.toPx() * k),
                topLeft = Offset(cx - 220.dp.toPx() * k, src), size = Size(440.dp.toPx() * k, bottom - src))
            // The glow at the source.
            drawCircle(Brush.radialGradient(listOf(Color(0xFFE6F1FF).copy(alpha = 0.55f), Color.Transparent), center = Offset(cx, src), radius = 60.dp.toPx() * k), 60.dp.toPx() * k, Offset(cx, src))
            // Pool of light on the glass floor.
            val pw = 360.dp.toPx() * k; val ph = 80.dp.toPx() * k
            drawOval(Brush.radialGradient(listOf(Color(0xFFB4D4FF).copy(alpha = 0.26f), Color.Transparent), center = Offset(cx, bottom), radius = pw / 2f),
                topLeft = Offset(cx - pw / 2f, bottom - ph / 2f), size = Size(pw, ph))
        }
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val bottom = beamTo.toPx().coerceAtMost(size.height)
            // The fixture: a slim dark housing with a soft lit lens.
            val fw = 84.dp.toPx() * k
            drawRoundRect(Color(0xFF0F1D3D), Offset(cx - fw / 2f, 0f), Size(fw, 7.dp.toPx() * k), CornerRadius(7.dp.toPx() * k))
            drawRoundRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFEAF2FF).copy(alpha = 0.35f), Color.Transparent), startX = cx - fw / 2f, endX = cx + fw / 2f),
                Offset(cx - fw / 2f + 14.dp.toPx() * k, 5.5f.dp.toPx() * k), Size(fw - 28.dp.toPx() * k, 1.5f.dp.toPx() * k), CornerRadius(1.dp.toPx()))
        }
    }
}

/**
 * The air under the lamp (owner's choice in editor v18, 13/12: "Névoa viva" with the high-level dust). Drawn OVER
 * the cases, like the editor: (1) fog — soft clouds drifting inside the beam; (2) the air itself — a fine haze
 * texture sliding slowly, fading near the floor; (3) a few real flakes and fibres, irregular, turning, lit only
 * inside the beam, with a faint streak along their motion; (4) two big out-of-focus specks near the camera with a
 * brighter rim and a hint of colour fringe. No glints. Sizes are the editor's (443 wide) × k; it only redraws
 * (the clock is read in the draw phase) and stops with the Home.
 */
@Composable
internal fun ShelfAir(k: Float, beamTo: Dp, modifier: Modifier = Modifier) {
    val clock = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = androidx.compose.runtime.withFrameMillis { it }
        while (true) androidx.compose.runtime.withFrameMillis { clock.floatValue = (it - start) / 1000f }
    }
    val sprites = remember { AirSprites.make() }
    // Flakes: [x, y, size, phase, spin, rot, kind(1 = fibre), sprite]; x in -1..1 across the beam, y 0..1 down it.
    val flakes = remember {
        val r = kotlin.random.Random(41)
        List(26) { i -> floatArrayOf(r.nextFloat() * 2f - 1f, r.nextFloat(), if (i < 4) 0.4f + r.nextFloat() * 0.2f else 0.2f + r.nextFloat() * 0.25f,
            r.nextFloat() * 99f, 0.15f + r.nextFloat() * 0.4f, r.nextFloat() * 6.28f, if (i < 4) 1f else 0f, (i % 5).toFloat()) }
    }
    val fog = remember {
        val r = kotlin.random.Random(5)
        List(9) { floatArrayOf(r.nextFloat() * 2f - 1f, 0.15f + r.nextFloat() * 0.8f, 70f + r.nextFloat() * 70f, 34f + r.nextFloat() * 30f, 0.015f + r.nextFloat() * 0.02f, r.nextFloat() * 99f) }
    }
    val last = remember { FloatArray(1) }
    Canvas(modifier.graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
        val T = clock.floatValue
        val dt = (T - last[0]).coerceIn(0f, 0.05f); last[0] = T
        val u = k * density
        val cx = size.width / 2f
        val top = 16.dp.toPx() * k
        val H = (beamTo.toPx() - top).coerceAtLeast(1f)
        fun nz(t: Float, a: Float) = kotlin.math.sin(t * 0.31f + a) * 0.5f + kotlin.math.sin(t * 0.17f + a * 2.3f) * 0.33f + kotlin.math.sin(t * 0.53f + a * 4.1f) * 0.17f
        fun halfAt(y: Float) = (34f + y * 137f) * u
        val breath = 0.91f + 0.09f * kotlin.math.sin(T * 0.9f)
        val beam = Path().apply { moveTo(cx - 34f * u, top); lineTo(cx + 34f * u, top); lineTo(cx + 171f * u, top + H); lineTo(cx - 171f * u, top + H); close() }
        val plus = androidx.compose.ui.graphics.BlendMode.Plus
        clipPath(beam) {
            // (1) fog clouds
            for (f in fog) {
                val y = top + f[1] * H
                val x = cx + (f[0] * 0.6f + nz(T * f[4] * 20f, f[5]) * 0.45f) * halfAt(f[1])
                val rx = f[2] * (0.6f + f[1] * 0.6f) * u
                val a = (0.05f + 0.03f * kotlin.math.sin(T * 0.4f + f[5])) * breath
                withTransform({ scale(1f, f[3] * u / rx, pivot = Offset(x, y)) }) {
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFC8E1FF).copy(alpha = a), Color(0x00C8E1FF)), center = Offset(x, y), radius = rx), rx, Offset(x, y), blendMode = plus)
                }
            }
            // (2) the air: two layers of haze texture sliding at different speeds
            val hz = sprites.haze
            for (l in 0..1) {
                val sc = (if (l == 1) 1.6f else 2.4f) * u
                val w = 128f * sc; val h = 256f * sc
                val ox = (((T * (if (l == 1) 3f else -2f)) * u) % w + w) % w
                val oy = (((T * (if (l == 1) 5f else 3f)) * u) % h + h) % h
                var xx = cx - 200f * u - ox
                while (xx < cx + 200f * u) {
                    var yy = top - oy
                    while (yy < top + H) {
                        drawImage(hz, dstOffset = androidx.compose.ui.unit.IntOffset(xx.toInt(), yy.toInt()), dstSize = androidx.compose.ui.unit.IntSize(w.toInt() + 1, h.toInt() + 1),
                            alpha = (if (l == 1) 0.10f else 0.13f) * breath, blendMode = plus)
                        yy += h
                    }
                    xx += w
                }
            }
        }
        // The haze fades out towards the floor (and a little at the lamp).
        drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.2f), 0.35f to Color.Transparent, 1f to Color.Black, startY = top, endY = top + H),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstOut)
        // (3) flakes and fibres
        for (p in flakes) {
            val vx = nz(T * 0.13f + p[1] * 2f, p[3]) * 0.035f
            val vy = 0.004f + nz(T * 0.11f + p[0] * 2f, p[3] + 4f) * 0.012f
            p[0] += vx * dt; p[1] += vy * dt
            if (p[1] > 1f) p[1] -= 1f; if (p[1] < 0f) p[1] += 1f
            if (p[0] > 1.1f) p[0] = -1.1f; if (p[0] < -1.1f) p[0] = 1.1f
            val half = halfAt(p[1])
            val x = cx + p[0] * half; val y = top + 4f * u + p[1] * (H - 8f * u)
            val edge = ((1f - kotlin.math.abs(p[0])) / 0.3f).coerceIn(0f, 1f)
            val lit = edge * edge * (1f - 0.6f * p[1]) * (p[1] * 6f).coerceAtMost(1f) * ((1f - p[1]) * 5f).coerceAtMost(1f)
            val s0 = 0.5f + 0.5f * kotlin.math.sin(T * p[4] * 2f + p[3])
            val glance = 0.25f + 0.75f * s0 * s0 * s0
            val fibre = p[6] > 0f
            val a = (lit * glance * (if (fibre) 0.7f else 1.05f)).coerceAtMost(1f)
            if (a < 0.02f) continue
            val img = if (fibre) sprites.fibres[p[7].toInt() % 2] else sprites.flakes[p[7].toInt()]
            val sz = (if (fibre) 64f else 48f) * p[2] * u
            val sp = kotlin.math.hypot(vx * half, vy * H)
            val dir = Math.toDegrees(kotlin.math.atan2(vy * H, vx * half).toDouble()).toFloat()
            withTransform({ translate(x, y); rotate(dir, Offset.Zero) }) {
                drawImage(img, dstOffset = androidx.compose.ui.unit.IntOffset((-sz / 2f - sp * 0.6f).toInt(), (-sz / 2f).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize((sz + sp * 1.2f).toInt().coerceAtLeast(1), sz.toInt().coerceAtLeast(1)), alpha = a * 0.35f, blendMode = plus)
            }
            withTransform({ translate(x, y); rotate(Math.toDegrees((p[5] + T * p[4] * 0.4f).toDouble()).toFloat(), Offset.Zero) }) {
                drawImage(img, dstOffset = androidx.compose.ui.unit.IntOffset((-sz / 2f).toInt(), (-sz / 2f).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(sz.toInt().coerceAtLeast(1), sz.toInt().coerceAtLeast(1)), alpha = a, blendMode = plus)
            }
        }
        // (4) two big out-of-focus specks near the camera
        for (b in NearSpecks) {
            val bx = b[0]; val by = b[1]; val bs = b[2]; val bp = b[3]
            val t = (by + T * 0.006f) % 1f
            val x = cx + (bx + nz(T * 0.08f, bp) * 0.15f) * halfAt(t)
            val y = top + t * H
            val lit = kotlin.math.sin(t * 3.1416f) * (1f - kotlin.math.abs(bx) * 0.6f)
            val d = bs * 2f * u
            if (lit > 0.01f) drawImage(sprites.bokeh, dstOffset = androidx.compose.ui.unit.IntOffset((x - d / 2f).toInt(), (y - d / 2f).toInt()),
                dstSize = androidx.compose.ui.unit.IntSize(d.toInt(), d.toInt()), alpha = (0.55f * lit).coerceIn(0f, 1f), blendMode = plus)
        }
    }
}

private val NearSpecks = listOf(floatArrayOf(-0.35f, 0.25f, 22f, 3f), floatArrayOf(0.55f, 0.6f, 30f, 8f))

/** The air's textures, made once in memory (no files): haze noise, five flakes, two fibres, one lens speck. */
private class AirSprites(
    val haze: androidx.compose.ui.graphics.ImageBitmap,
    val flakes: List<androidx.compose.ui.graphics.ImageBitmap>,
    val fibres: List<androidx.compose.ui.graphics.ImageBitmap>,
    val bokeh: androidx.compose.ui.graphics.ImageBitmap,
) {
    companion object {
        private var cached: AirSprites? = null
        fun make(): AirSprites = cached ?: build().also { cached = it }

        private fun build(): AirSprites {
            // Haze: three octaves of smoothed value noise; only the denser parts show.
            val r = kotlin.random.Random(77)
            val grid = FloatArray(16 * 32) { r.nextFloat() }
            fun v(x: Int, y: Int) = grid[(((y % 32) + 32) % 32) * 16 + (((x % 16) + 16) % 16)]
            fun sm(t: Float) = t * t * (3f - 2f * t)
            val px = IntArray(128 * 256)
            for (y in 0 until 256) for (x in 0 until 128) {
                var a = 0f; var amp = 1f; var tot = 0f
                for (o in 0..2) {
                    val f = (8 shr o).toFloat()
                    val X = x / f; val Y = y / f
                    val xi = kotlin.math.floor(X).toInt(); val yi = kotlin.math.floor(Y).toInt()
                    val tx = sm(X - xi); val ty = sm(Y - yi)
                    val n = (v(xi, yi) * (1 - tx) + v(xi + 1, yi) * tx) * (1 - ty) + (v(xi, yi + 1) * (1 - tx) + v(xi + 1, yi + 1) * tx) * ty
                    a += n * amp; tot += amp; amp *= 0.5f
                }
                a /= tot
                val al = (((a - 0.42f) * 2.2f).coerceIn(0f, 1f) * 255).toInt()
                px[y * 128 + x] = (al shl 24) or (210 shl 16) or (228 shl 8) or 255
            }
            val haze = android.graphics.Bitmap.createBitmap(px, 128, 256, android.graphics.Bitmap.Config.ARGB_8888)
            fun bmp(w: Int, h: Int, draw: (android.graphics.Canvas) -> Unit) =
                android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { draw(android.graphics.Canvas(it)) }
            fun argb(a: Float, rr: Int, gg: Int, bb: Int) = android.graphics.Color.argb((a * 255).toInt(), rr, gg, bb)
            // Flakes: a few overlapping soft blobs make an irregular speck.
            val flakes = (0..4).map { n ->
                bmp(48, 48) { c ->
                    val rr = kotlin.random.Random(100 + n)
                    repeat(3 + n % 3) {
                        val x = 24f + (rr.nextFloat() - 0.5f) * 14f; val y = 24f + (rr.nextFloat() - 0.5f) * 10f; val rad = 4f + rr.nextFloat() * 6f
                        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                        p.shader = android.graphics.RadialGradient(x, y, rad, intArrayOf(argb(0.95f, 245, 249, 255), argb(0.45f, 235, 244, 255), argb(0f, 235, 244, 255)), floatArrayOf(0f, 0.6f, 1f), android.graphics.Shader.TileMode.CLAMP)
                        c.drawCircle(x, y, rad, p)
                    }
                }.asImageBitmap()
            }
            // Fibres: a thin curved hair with a soft glow.
            val fibres = (0..1).map { n ->
                bmp(64, 64) { c ->
                    val rr = kotlin.random.Random(200 + n)
                    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        style = android.graphics.Paint.Style.STROKE; strokeWidth = 1.3f; strokeCap = android.graphics.Paint.Cap.ROUND
                        color = argb(0.85f, 240, 247, 255); setShadowLayer(3f, 0f, 0f, argb(0.8f, 220, 236, 255))
                    }
                    val path = android.graphics.Path().apply {
                        moveTo(12f, 32f + (rr.nextFloat() - 0.5f) * 16f)
                        cubicTo(26f, 10f + rr.nextFloat() * 20f, 38f, 54f - rr.nextFloat() * 20f, 52f, 32f + (rr.nextFloat() - 0.5f) * 16f)
                    }
                    c.drawPath(path, p)
                }.asImageBitmap()
            }
            // Lens speck: a soft disc with a brighter rim; red and blue rings a hair apart give the colour fringe.
            val bokeh = bmp(96, 96) { c ->
                fun ring(dx: Float, rr: Int, gg: Int, bb: Int) {
                    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                    p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.ADD)
                    p.shader = android.graphics.RadialGradient(48f + dx, 48f, 44f,
                        intArrayOf(argb(0.10f, rr, gg, bb), argb(0.16f, rr, gg, bb), argb(0.34f, rr, gg, bb), argb(0f, rr, gg, bb)),
                        floatArrayOf(0f, 0.82f, 0.93f, 1f), android.graphics.Shader.TileMode.CLAMP)
                    c.drawCircle(48f + dx, 48f, 44f, p)
                }
                ring(-1.2f, 255, 190, 170); ring(1.2f, 160, 200, 255); ring(0f, 230, 240, 255)
            }.asImageBitmap()
            return AirSprites(haze.asImageBitmap(), flakes, fibres, bokeh)
        }

    }
}

/** The console front: disc + memory card bay on the left; clock visor, the game, and the action on the right. */
@Composable
internal fun ConsoleSlab(
    game: GameInfo?, isLast: Boolean, forceEn: Boolean, k: Float, focus: Modifier,
    onPlay: (GameInfo) -> Unit, library: List<GameInfo> = emptyList(), modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(22.dp * k)
    val running = game != null && MainActivityRuntime.currentGame.value?.uri == game.uri &&
        (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING || MainActivityRuntime.eState.value == com.armsx2.EmuState.PAUSED)
    PlayTime.revision.value
    Box(
        modifier.fillMaxWidth().padding(horizontal = 20.dp * k)
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(Color(0xFF0C1730).copy(alpha = 0.92f))
            .border(1.dp, Blue.copy(alpha = 0.18f), shape)
            .padding(16.dp * k),
    ) {
        // A fixed height (owner, 13/12): the panel no longer grows with a two-line name and pushes the shelf around.
        Row(Modifier.fillMaxWidth().height(256.dp * k)) {
            // Left: the disc in its tray, the two memory card slots under it; on "Ver todos" there is no disc.
            // "Ver todos" (owner's choice "Pilha de capas", editor v14): three library cases fanned out, slots below.
            if (game == null) Box(Modifier.width(124.dp * k).fillMaxHeight()) {
                val pile = library.take(3)
                val fan = listOf(Triple(1, -14f, -26f), Triple(2, 14f, 26f), Triple(0, 0f, 0f))
                for ((idx, rot, dx) in fan) {
                    val g = pile.getOrNull(idx) ?: continue
                    Box(
                        Modifier.align(Alignment.TopCenter).padding(top = 22.dp * k).offset(x = dx.dp * k)
                            .graphicsLayer { rotationZ = rot }
                            .width(66.dp * k).height(94.dp * k)
                            .shadow(8.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                            .border(1.dp, Blue.copy(alpha = 0.18f), RoundedCornerShape(4.dp)),
                    ) { GameCoverArt(g, Modifier.fillMaxSize(), whole = false) }
                }
                Box(Modifier.align(Alignment.BottomCenter)) { MemoryBay(k) }
            } else
            Column(Modifier.width(124.dp * k).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = game != null,
                    enter = androidx.compose.animation.fadeIn(tween(200)) + androidx.compose.animation.scaleIn(tween(250), initialScale = 0.85f),
                    exit = androidx.compose.animation.fadeOut(tween(150)) + androidx.compose.animation.scaleOut(tween(200), targetScale = 0.85f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        DiscTray(game, 116.dp * k)
                        Spacer(Modifier.height(14.dp * k))
                    }
                }
                if (game != null) MemoryBay(k)
            }
            Spacer(Modifier.width(16.dp * k))
            // Right: visor, the inserted game, the action at the bottom.
            Column(Modifier.weight(1f).fillMaxHeight()) {
                ClockVisor(k)
                Spacer(Modifier.height(14.dp * k))
                Text(
                    (if (game == null) str("nexus.home.collectionBand") else if (isLast) str("nexus.home.continue") else str("nexus.home.onShelf")).uppercase(),
                    fontSize = (10 * k).sp, letterSpacing = (1 * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFF7FB3FF), maxLines = 1,
                )
                Text(
                    game?.displayTitle(forceEn) ?: str("nexus.home.library.count").replace("{n}", library.size.toString()),
                    fontSize = (21 * k).sp, lineHeight = (25 * k).sp, fontWeight = FontWeight.SemiBold, color = Ink,
                    maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp * k),
                )
                val meta by produceState("", game?.serial, library.size, PlayTime.revision.value) {
                    value = if (game == null) withContext(Dispatchers.IO) {
                        // Real data: total time played and how many genres the library has.
                        val serials = library.mapNotNull { it.serial }.distinct()
                        val total = serials.sumOf { PlayTime.playedSeconds(it) }
                        val genres = serials.mapNotNull { runCatching { com.armsx2.ui.nexus.GameGenre.of(context, it) }.getOrNull() }.distinct().size
                        listOfNotNull(
                            if (total > 0) com.armsx2.i18n.I18n.get("nexus.home.played").replace("{time}", PlayTime.formatPlayed(total)) else null,
                            if (genres > 0) com.armsx2.i18n.I18n.get("nexus.home.genres").replace("{n}", genres.toString()) else null,
                        ).joinToString(" · ")
                    } else withContext(Dispatchers.IO) {
                        val year = runCatching { com.armsx2.ui.nexus.GameGenre.yearOf(context, game.serial) }.getOrNull()
                        val fam = runCatching { com.armsx2.ui.nexus.GameGenre.of(context, game.serial) }.getOrNull()
                        val played = PlayTime.playedSeconds(game.serial)
                        listOfNotNull(
                            year?.toString(),
                            fam?.let { com.armsx2.i18n.I18n.get(it.labelKey) },
                            if (played > 0) com.armsx2.i18n.I18n.get("nexus.home.played").replace("{time}", PlayTime.formatPlayed(played)) else com.armsx2.i18n.I18n.get("nexus.home.notPlayed"),
                        ).joinToString(" · ")
                    }
                }
                if (meta.isNotEmpty()) Text(meta, fontSize = (13 * k).sp, color = Ink.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp * k))
                Spacer(Modifier.weight(1f).heightIn(min = 14.dp * k))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val pill = RoundedCornerShape(50)
                    Row(
                        focus.weight(1f).height(52.dp * k).padFocusRing(pill).clip(pill).background(Ink)
                            .clickable {
                                com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                                when {
                                    game == null -> UiNavigator.selectTab(MainTab.Library)
                                    running -> com.armsx2.ui.WindowImpl.showLibrary.value = false
                                    else -> onPlay(game)
                                }
                            },
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (game != null) {
                            Icon(painterResource(R.drawable.ic_nx_play), null, tint = Color(0xFF071330), modifier = Modifier.size(18.dp * k))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            when {
                                game == null -> str("nexus.home.openLibrary")
                                running -> str("nexus.home.backToGame")
                                isLast -> str("nexus.home.continueShort")
                                else -> str("nexus.home.playNow")
                            },
                            fontSize = (18 * k).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF071330), maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/** The inserted game's disc in a recessed tray; turns slowly and brakes to a stop while a game runs. */
@Composable
private fun DiscTray(game: GameInfo?, size: Dp) {
    val spin = remember { FloatArray(2).also { it[1] = 40f } }
    val angle = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) androidx.compose.runtime.withFrameMillis { t ->
            val dt = if (last == 0L) 0f else ((t - last) / 1000f).coerceAtMost(0.05f)
            last = t
            val target = if (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING) 0f else 40f
            spin[1] = if (target < spin[1]) maxOf(target, spin[1] - 45f * dt) else minOf(target, spin[1] + 30f * dt)
            spin[0] = (spin[0] + spin[1] * dt) % 360f
            angle.floatValue = spin[0]
        }
    }
    Box(
        Modifier.size(size).drawBehind {
            // The tray: a dark ring sunk into the console, with a faint lit edge.
            drawCircle(Color(0xFF050B1C), radius = this.size.minDimension / 2f)
            drawCircle(Blue.copy(alpha = 0.12f), radius = this.size.minDimension / 2f, style = Stroke(1.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) {
        if (game != null) com.armsx2.ui.nexus.NexusDisc(game, size - 8.dp, { angle.floatValue })
    }
}

/** Two memory card slots (MC1/MC2). A card sits in a slot when its file exists; it drops in when the Home
 *  opens and rises out of the slot when tapped, then the Memory Card screen opens. */
@Composable
private fun MemoryBay(k: Float) {
    val context = LocalContext.current
    val present by produceState(listOf(false, false)) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val dir = com.armsx2.MemoryCardBackup.cardsDir(context)
                val files = dir.listFiles().orEmpty()
                val sys = com.armsx2.config.ConfigStore.loadGlobal().system
                fun has(enabled: Boolean, name: String) = enabled && name.isNotBlank() && files.any { it.name.equals(name, ignoreCase = true) }
                listOf(has(sys.memoryCardSlot1Enabled, sys.memoryCardSlot1Filename), has(sys.memoryCardSlot2Enabled, sys.memoryCardSlot2Filename))
            }.getOrDefault(listOf(false, false))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp * k)) {
        for (i in 0..1) SlotTile(i + 1, present[i], k)
    }
}

@Composable
private fun SlotTile(n: Int, present: Boolean, k: Float) {
    val scope = rememberCoroutineScope()
    // The card simply sits in its slot (owner, 13/12: no settling animation on opening). Only when tapped it
    // rises out of the slot, and the Memory Card screen opens.
    val lift = remember { Animatable(0f) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(8.dp * k)
        Box(
            Modifier.width(58.dp * k).height(44.dp * k).padFocusRing(shape)
                .clickable {
                    com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                    scope.launch {
                        // The card rises out of its slot, then the Memory Card screen opens.
                        if (present) lift.animateTo(-14f, spring(dampingRatio = 0.8f, stiffness = 500f))
                        delay(60)
                        UiNavigator.openFrom(AppRoute.MemoryCardManager())
                        delay(400); lift.snapTo(0f)
                    }
                }
                .drawBehind {
                    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF0A1430), Color(0xFF050B1C))), cornerRadius = CornerRadius(8.dp.toPx() * k))
                    drawRoundRect(Color.Black.copy(alpha = 0.55f), cornerRadius = CornerRadius(8.dp.toPx() * k), style = Stroke(3.dp.toPx()))
                    drawLine(Blue.copy(alpha = 0.18f), Offset(6f, size.height), Offset(size.width - 6f, size.height), 1.dp.toPx())
                    drawRoundRect(Color(0xFF02050D), Offset(7.dp.toPx() * k, 25.dp.toPx() * k), Size(size.width - 14.dp.toPx() * k, 6.dp.toPx() * k), CornerRadius(2.dp.toPx()))
                },
        ) {
            if (present) {
                Box(
                    Modifier.offset(x = 12.dp * k, y = (-8).dp * k).width(34.dp * k).height(33.dp * k)
                        .graphicsLayer { translationY = lift.value * density },
                ) { MiniCard(Modifier.fillMaxSize()) }
            }
        }
        Spacer(Modifier.height(5.dp * k))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.dp).clip(CircleShape).background(if (present) Blue else Ink.copy(alpha = 0.2f)))
            Spacer(Modifier.width(4.dp))
            Text("MC$n", fontSize = (10 * k).sp, letterSpacing = (0.8 * k).sp, fontWeight = FontWeight.SemiBold, color = if (present) Blue else Dim, maxLines = 1)
        }
    }
}

/** The PS2 memory card, drawn (same shape as the library's): black body, ribbed top, PS2 label, LED. */
@Composable
private fun MiniCard(modifier: Modifier) {
    val tm = androidx.compose.ui.text.rememberTextMeasurer()
    Canvas(modifier) {
        val x = { v: Float -> v / 42f * size.width }; val y = { v: Float -> v / 40f * size.height }
        val body = Path().apply { moveTo(x(1f), y(1f)); lineTo(x(35f), y(1f)); lineTo(x(41f), y(7f)); lineTo(x(41f), y(40f)); lineTo(x(1f), y(40f)); close() }
        drawPath(body, Color(0xFF17181C))
        drawPath(body, Color(0xFF3A3C44), style = Stroke(1f))
        drawLine(Color.White.copy(alpha = 0.18f), Offset(x(2f), y(2f)), Offset(x(34.5f), y(2f)), 1f)
        for (i in 0 until 4) drawRoundRect(Color(0xFF2C2E35), topLeft = Offset(x(9f), y(4f + i * 2.6f)), size = Size(x(24f), y(1.1f)), cornerRadius = CornerRadius(1f))
        drawRoundRect(Color(0xFF0F1013), topLeft = Offset(x(6f), y(16f)), size = Size(x(30f), y(24f)), cornerRadius = CornerRadius(2f))
        // No light on the card itself (owner, 13/12): the slot's dot under it shows the card is there.
        val t = tm.measure("PS2", TextStyle(color = Color(0xFFD8DAE0), fontSize = (size.height * 0.2f / density).sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic))
        drawText(t, topLeft = Offset((size.width - t.size.width) / 2f, y(19f)))
    }
}

/** The console's visor: the time in thin digits with a soft glow, the date, battery and temperature. */
@Composable
private fun ClockVisor(k: Float) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var battery by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            battery = runCatching {
                val i = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
                val level = i?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = i?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                val temp = i?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
                if (level < 0 || scale <= 0 || temp == Int.MIN_VALUE) null else (level * 100 / scale) to (temp / 10)
            }.getOrNull()
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val time = remember(now) { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(now)) }
    val date = remember(now) { java.text.SimpleDateFormat("EEE · dd MMM", java.util.Locale.getDefault()).format(java.util.Date(now)).uppercase().replace(".", "") }
    val shape = RoundedCornerShape(16.dp * k)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Color(0xFF050B1C).copy(alpha = 0.55f)).border(1.dp, Blue.copy(alpha = 0.16f), shape)
            .padding(horizontal = 14.dp * k, vertical = 10.dp * k),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            time, fontSize = (36 * k).sp, lineHeight = (38 * k).sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (1 * k).sp, color = Ink, maxLines = 1, softWrap = false,
            style = TextStyle(shadow = Shadow(Blue.copy(alpha = 0.45f), Offset.Zero, 24f)), modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(date, fontSize = (10.5f * k).sp, letterSpacing = (1.2f * k).sp, fontWeight = FontWeight.SemiBold, color = Blue, maxLines = 1, softWrap = false)
            battery?.let { (p, c) -> Text("$p% · $c °C", fontSize = (11 * k).sp, color = Dim, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp)) }
        }
    }
}
