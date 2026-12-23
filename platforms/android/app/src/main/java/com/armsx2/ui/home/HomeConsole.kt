package com.armsx2.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.asComposePath
import com.armsx2.ui.Thermometer
import com.armsx2.ui.HeatNotice
import com.armsx2.ui.HeatAmber
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.wrapContentHeight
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
import kotlin.math.roundToInt

/*
 * The Home's "Estante + Console" (owner's approval in editor XyVsJeS9Q2GgoRSsQJvzpV, 13/12, after the two
 * designers' review of the whole screen): a shelf of PS2 cases under a lamp on the top half, the front of a
 * console on the bottom half. The case in the middle of the shelf is "the inserted game": the backdrop, the
 * disc, the name and the button all show it. All sizes are the editor's (443 dp wide phone) times k.
 */

private val Ink = Color(0xFFEAF2FF)
private val Blue = Color(0xFF8CC0FF)
private val Grey = Color(0xFFA9BBDA)
private val Dim = Color(0xFF8A9BBD)

/** Ink printed on the shell: a dark lip above, a faint light catch below. */
private val Printed = TextStyle(fontFamily = com.armsx2.ui.theme.NexusPlexCondensed, shadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, -1.5f), 0f))

/** The console shell: matte night-blue plastic, a soft highlight at the top-left, a faint vertical grain and a
 *  chamfered edge (light top lip, dark bottom lip). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawConsoleShell(radius: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF121E3E), Color(0xFF0A1430), Color(0xFF050B1C))))
    drawRect(Brush.radialGradient(listOf(Color(0xFF8A9BBD).copy(alpha = 0.10f), Color.Transparent), center = Offset(size.width * 0.3f, 0f), radius = size.width * 0.9f))
    var x = 0f; val step = 3.dp.toPx()
    while (x < size.width) { drawLine(Color.White.copy(alpha = 0.012f), Offset(x, 0f), Offset(x, size.height), 1f); x += step }
    drawRoundRect(Color(0xFF8CC0FF).copy(alpha = 0.16f), Offset(1f, 1f), Size(size.width - 2f, size.height - 2f), CornerRadius(radius), style = Stroke(1.dp.toPx()), blendMode = androidx.compose.ui.graphics.BlendMode.SrcOver)
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), startY = size.height - 4.dp.toPx(), endY = size.height))
}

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
            // A recessed panel in the shell: darker floor, inner shadow from the top lip, lit lower edge.
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1430), Color(0xFF0A1430))))
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), endY = 8.dp.toPx()))
            }
            .border(1.dp, Color(0xFF1E2C50), shape)
            .padding(horizontal = 18.dp * k),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(str("nexus.home.shelf").uppercase(), fontSize = (10 * k).sp, letterSpacing = (2.2 * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFF8A9BBD), maxLines = 1, style = Printed)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(str("nexus.home.library.count").replace("{n}", games.size.toString()), fontSize = (24 * k).sp, fontWeight = FontWeight.Light, letterSpacing = (1 * k).sp, color = Color(0xFFC8DCFF), maxLines = 1, style = Printed)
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
 * The top of the Home (owner, editor v46, "Mix A"): the greeting of the time of day, the NEXUS2 wordmark thin and
 * widely spaced, a line of light under it that lights up from right to left and goes dim again from right to left
 * (a dim line always stays), and "Ready to play?". Centred.
 */
@Composable
internal fun BrandHero(k: Float, modifier: Modifier = Modifier) {
    var hour by remember { androidx.compose.runtime.mutableIntStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) }
    LaunchedEffect(Unit) { while (true) { delay(60_000); hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) } }
    // A phrase of the time of day (owner, 20/12, "Entre fios"): three per period, one drawn at each entry into the Home.
    val period = when { hour < 5 -> "dawn"; hour < 12 -> "morning"; hour < 18 -> "afternoon"; else -> "evening" }
    // The light plays once per valid entry into the Home (owner, 15/12: HomeEntry), not on every composition.
    val entry = HomeEntry.count.intValue
    val ph = remember { Animatable(1f) }
    // Reduced animations on the phone (owner, 19/12, item 8): no light, the phrase stays lit.
    val reduced = rememberReducedMotion()
    LaunchedEffect(entry) {
        if (reduced) { HomeEntry.played = entry; return@LaunchedEffect }
        if (entry > HomeEntry.played) {
            HomeEntry.played = entry
            ph.snapTo(0f)
            ph.animateTo(1f, tween(3200, easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    // After the entry the phrase keeps a slow wave of light (owner, editor v93): a pass, then a pause.
    val wave = remember { Animatable(0f) }
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        while (true) { wave.snapTo(0f); wave.animateTo(1f, tween(5200, easing = androidx.compose.animation.core.LinearEasing)) }
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val pick = remember(entry, period) { kotlin.random.Random.nextInt(3) + 1 }
        GreetingOrHeat(str("nexus.home.greet.$period.$pick"), night = hour < 5 || hour >= 18, k = k, reduced = reduced)
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append("Nexus"); pushStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFF8CC0FF))); append("2"); pop()
            },
            // As the approved editor of the 9 design improvements shows it (19/12): "Nexus2" in Saira ExtraLight, 36 px,
            // .01em (the capitals rule of item 1 reached the logo there too).
            fontSize = (36 * k).sp, lineHeight = (38 * k).sp, letterSpacing = (0.36f * k).sp, fontWeight = FontWeight.ExtraLight, color = Ink, maxLines = 1, softWrap = false,
            fontFamily = com.armsx2.ui.theme.NexusSaira, modifier = Modifier.padding(top = 6.dp * k),
        )
        // The light (owner, editor v57, after his reference): a hot point crosses left → right, swelling in the middle
        // with a soft halo and a faint reflection; the line exists only where the light has passed — a trail that
        // fades behind it and drains off the end before the next pass.
        // The drawing area is wider and taller than the line (owner, 15/12: the halo was being cut at the edges).
        OpticalSweep({ ph.value }, 210.dp * k)
        // "Pronto para jogar?" (owner, editor v93): a little dim until a wave of light lights its letters up white. On
        // an entry the wave runs with the line's point; afterwards it keeps passing slowly, with a pause between passes.
        Text(str("nexus.home.ready"), fontSize = (17 * k).sp, letterSpacing = (17 * 0.02f * k).sp, fontWeight = FontWeight.Light,
            color = if (reduced) Ink else Color(0xFF8A9BBD), maxLines = 1,
            style = TextStyle(fontFamily = com.armsx2.ui.theme.NexusPlexCondensed, shadow = Shadow(Color(0xFF8CC0FF).copy(alpha = 0.30f), Offset.Zero, 12f)),
            modifier = Modifier.padding(top = 4.dp * k)
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (reduced) return@drawWithContent
                    fun ease(x: Float) = if (x < 0.5f) 2f * x * x else 1f - (-2f * x + 2f).let { it * it } / 2f
                    val band = size.width * 0.8f
                    val v = ph.value
                    val p = if (v < 1f) 0.92f * ease((v / 0.74f).coerceAtMost(1f)) else ease((wave.value / 0.55f).coerceAtMost(1f))
                    val c = -band / 2f + (size.width + band) * p
                    drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.375f to Color(0xFFEAF2FF), 0.5f to Color.White, 0.625f to Color(0xFFEAF2FF), 1f to Color.Transparent,
                        startX = c - band / 2f, endX = c + band / 2f), blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop)
                })
    }
}

private const val HEAT_HOME_MS = 4600L

/** The greeting row; while the phone is hot the warning takes its place for a few seconds, then the greeting
 *  comes back (owner, 21/12, "Aviso B"): nothing covers the logo. */
@Composable
private fun GreetingOrHeat(text: String, night: Boolean, k: Float, reduced: Boolean) {
    DisposableEffect(Unit) {
        HeatNotice.homeHosts.intValue += 1
        onDispose { HeatNotice.homeHosts.intValue -= 1 }
    }
    val heat = HeatNotice.celsius.value
    val token = HeatNotice.token.intValue
    val covered = HeatNotice.gameCoversHome()
    // The few seconds only count while the row can be seen: after the boot logo, and with no game over the Home.
    LaunchedEffect(token, covered) {
        if (HeatNotice.celsius.value == null || covered) return@LaunchedEffect
        com.armsx2.ui.nexus.NexusBoot.awaitHome()
        delay(HEAT_HOME_MS)
        HeatNotice.dismiss(token)
    }
    var shown by remember { mutableStateOf(heat) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(heat) {
        if (heat != shown) {
            if (!reduced) fade.animateTo(0f, tween(200))
            shown = heat
        }
        if (reduced) fade.snapTo(1f) else fade.animateTo(1f, tween(200))
    }
    // ModulateAlpha: an offscreen layer would cut the moon's halo, which is drawn outside the row.
    Box(Modifier.graphicsLayer { alpha = fade.value; compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha }) {
        val c = shown
        if (c == null) GreetingBetweenLines(text, night, k) else HeatBetweenLines(str("nexus.home.heat").replace("%d", c.toString()), k)
    }
}

/** The heat warning drawn like "Entre fios", in amber, with a thermometer where the moon hangs. */
@Composable
private fun HeatBetweenLines(text: String, k: Float) {
    val line = HeatAmber.copy(alpha = 0.55f)
    Row(Modifier.height(18.dp * k), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(26.dp * k).height(1.dp).background(line))
        Spacer(Modifier.width(12.dp * k))
        Thermometer(Modifier.size(width = 10.dp * k, height = 18.dp * k))
        Spacer(Modifier.width(8.dp * k))
        Text(text, fontSize = (16 * k).sp, lineHeight = (20 * k).sp, fontWeight = FontWeight.Medium, color = HeatAmber,
            maxLines = 1, softWrap = false, fontFamily = com.armsx2.ui.theme.NexusPlexCondensed,
            modifier = Modifier.wrapContentHeight(unbounded = true))
        Spacer(Modifier.width(8.dp * k + 10.dp * k))
        Spacer(Modifier.width(12.dp * k))
        Box(Modifier.width(26.dp * k).height(1.dp).background(line))
    }
}

/**
 * The greeting "Entre fios" (owner, 20/12): the phrase of the time of day in blue between two short lines, with a
 * glowing moon in front of it only at dawn and at night. The phrase itself sits on the centre line, under the logo:
 * the moon hangs in the left gap and an equal empty gap balances it on the right, so both lines stay the same
 * distance from the words. The moon is drawn outside the row's height, so the logo below doesn't move down.
 */
@Composable
internal fun GreetingBetweenLines(text: String, night: Boolean, k: Float) {
    val line = Color(0xFF4A5E8E)
    val moon = 26.dp * k
    val gap = 12.dp * k
    val inner = 8.dp * k
    val density = LocalDensity.current
    val style = TextStyle(fontFamily = com.armsx2.ui.theme.NexusOxanium, fontSize = (17 * k).sp, lineHeight = (21 * k).sp,
        letterSpacing = (0.4f * k).sp, fontWeight = FontWeight.Normal,
        shadow = Shadow(Color(0xFF3C8CFF).copy(alpha = 0.45f), Offset.Zero, with(density) { 6.dp.toPx() }))
    val textW = rememberTextMeasurer().measure(text, style, maxLines = 1, softWrap = false).size.width
    // Both lines, both gaps and, at night, the moon's room on each side.
    val fixed = with(density) { (26.dp * k * 2f + gap * 2f + if (night) (moon + inner) * 2f else 0.dp).toPx() }
    // Real pixels: the interface-size setting scales the density, not the screen.
    val room = LocalContext.current.resources.displayMetrics.widthPixels
    val fit = ((room - fixed) / textW.coerceAtLeast(1)).coerceIn(0.7f, 1f)
    Row(Modifier.height(18.dp * k), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(26.dp * k).height(1.dp).background(line))
        Spacer(Modifier.width(gap))
        if (night) {
            Box(Modifier.width(moon).height(18.dp * k), contentAlignment = Alignment.Center) { GlowMoon(Modifier.requiredSize(moon)) }
            Spacer(Modifier.width(inner))
        }
        // Capitals only for what is printed on the console (owner, 19/12, item 1): the greeting is written normally.
        Text(text, style = style.copy(fontSize = style.fontSize * fit), color = Color(0xFF8CC0FF),
            maxLines = 1, softWrap = false, modifier = Modifier.wrapContentHeight(unbounded = true))
        if (night) Spacer(Modifier.width(inner + moon))
        Spacer(Modifier.width(gap))
        Box(Modifier.width(26.dp * k).height(1.dp).background(line))
    }
}

/** The moon of "Lua em destaque" (owner, 20/12): a light crescent with a soft blue halo around it. */
@Composable
private fun GlowMoon(modifier: Modifier) {
    val crescent = remember {
        androidx.compose.ui.graphics.vector.PathParser()
            .parsePathString("M10.6 1.6a6.4 6.4 0 1 0 3.8 10.6A5.6 5.6 0 0 1 10.6 1.6z").toPath()
    }
    Canvas(modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        // Halo: 9 dp beyond the moon on each side, #3C8CFF at .45 fading out at 65% of its radius.
        val r = size.width / 2f + size.width * 9f / 26f
        drawCircle(Brush.radialGradient(0f to Color(0xFF3C8CFF).copy(alpha = 0.45f), 0.65f to Color(0xFF3C8CFF).copy(alpha = 0f), center = c, radius = r), r, c)
        val sc = size.width / 16f
        withTransform({ scale(sc, sc, pivot = Offset.Zero) }) { drawPath(crescent, Color(0xFFC8DCFF)) }
    }
}

/** The optical light (owner, editor v57): a hot point crosses left → right along a line of [lineWidth], swelling in the
 *  middle with a halo and a faint reflection, the line existing only where the light has passed. [progress] 0 → 1 runs
 *  one pass; at 1 nothing is drawn. Shared by the Home's NEXUS2 and the Library's title (owner, 17/12). */
@Composable
internal fun OpticalSweep(progress: () -> Float, lineWidth: Dp, modifier: Modifier = Modifier) {
    val k = lineWidth / 210.dp
    Box(modifier.width(lineWidth).height(12.dp * k), contentAlignment = Alignment.Center) {
        Canvas(Modifier.requiredSize(390.dp * k, 70.dp * k).graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
            val lx = 90.dp.toPx() * k
            val w = 210.dp.toPx() * k; val cy = 35.dp.toPx() * k; val v = progress()
            if (v < 1f) translate(left = lx) {
            // The end dissolves in place (owner, editor v88): the point slows down and goes out before the tip, the
            // line's far end fades over a long stretch, and the trail shrinks away without hitting an edge.
            fun ease(x: Float) = if (x < 0.5f) 2f * x * x else 1f - (-2f * x + 2f).let { it * it } / 2f
            fun lerp(k0: FloatArray, vv: FloatArray, t: Float): Float {
                if (t <= k0[0]) return vv[0]
                for (i in 1 until k0.size) if (t <= k0[i]) return vv[i - 1] + (vv[i] - vv[i - 1]) * (t - k0[i - 1]) / (k0[i] - k0[i - 1])
                return vv.last()
            }
            val run = ease((v / 0.74f).coerceAtMost(1f))
            val x = (0.04f + 0.86f * run) * w
            val glow = lerp(floatArrayOf(0f, 0.12f, 0.38f, 0.62f, 0.76f, 0.82f), floatArrayOf(0f, 0.4f, 1f, 0.45f, 0.08f, 0f), v)
            val sc = lerp(floatArrayOf(0f, 0.12f, 0.38f, 0.62f, 0.76f, 0.82f), floatArrayOf(0.4f, 0.65f, 1.4f, 0.75f, 0.45f, 0.4f), v)
            val m = if (v <= 0.74f) 0.96f - 0.86f * run else 0.10f - 0.10f * ease((v - 0.74f) / 0.26f)
            val peak = (0.88f - m) * w
            val h = 1.4f.dp.toPx() * k
            drawRect(Brush.horizontalGradient(0f to Color(0xFF1E5AFF).copy(alpha = 0f), 0.18f to Color(0xFF286EFF).copy(alpha = 0.7f), 0.45f to Color(0xFF3C8CFF),
                0.68f to Color(0xFF286EFF).copy(alpha = 0.55f), 0.86f to Color(0xFF286EFF).copy(alpha = 0.18f), 1f to Color(0xFF1E5AFF).copy(alpha = 0f)),
                Offset(0f, cy - h / 2f), Size(w, h))
            drawRect(Brush.horizontalGradient(0f to Color(0xFF2878FF).copy(alpha = 0f), 0.2f to Color(0xFF2878FF).copy(alpha = 0.35f), 0.6f to Color(0xFF2878FF).copy(alpha = 0.3f), 1f to Color(0xFF2878FF).copy(alpha = 0f)), Offset(0f, cy - h * 2f), Size(w, h * 4f), alpha = 0.5f)
            val env = lerp(floatArrayOf(0f, 0.08f, 0.58f, 0.80f, 0.96f), floatArrayOf(0f, 1f, 1f, 0.25f, 0f), v)
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.6f to Color.Black.copy(alpha = env), 1f to Color.Transparent, startX = peak - 0.36f * w, endX = peak + 0.24f * w),
                Offset.Zero, Size(w, size.height), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
            if (glow > 0.01f) {
                val c = Offset(x, cy)
                // Halo and reflection.
                withTransform({ scale(1f, 20f / 60f, pivot = c) }) {
                    val r = 60.dp.toPx() * k * (0.6f + 0.55f * (sc - 0.45f) / 0.95f)
                    drawCircle(Brush.radialGradient(0f to Color(0xFF3C8CFF).copy(alpha = 0.55f * glow), 0.6f to Color(0xFF1450DC).copy(alpha = 0.18f * glow), 1f to Color.Transparent, center = c, radius = r), r, c)
                }
                val rc = Offset(x, cy + 8.dp.toPx() * k)
                withTransform({ scale(1f, 5f / 25f, pivot = rc) }) {
                    val r = 25.dp.toPx() * k
                    drawCircle(Brush.radialGradient(listOf(Color(0xFF3278FF).copy(alpha = 0.35f * glow), Color.Transparent), center = rc, radius = r), r, rc)
                }
                // The hot point.
                withTransform({ scale(sc, sc * 4f / 46f, pivot = c) }) {
                    val r = 23.dp.toPx() * k
                    drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = glow), 0.35f to Color(0xFFBFE0FF).copy(alpha = glow), 0.65f to Color(0xFF3C8CFF).copy(alpha = 0.6f * glow), 1f to Color.Transparent, center = c, radius = r), r, c)
                }
            }
            }
        }
        }
}

/** What another screen writes on the console (Conquistas, owner 23/12): its two lines, a row of lights for [progress]
 *  (0..1, null = none) and the key. With [onKey] null the key plays the game, with the dive into the disc. */
internal class SlabFace(
    val label: String, val title: String, val progress: Float? = null,
    val key: String? = null, val showPlay: Boolean = false, val onKey: (() -> Unit)? = null,
)

/** The console front: disc + memory card bay on the left; clock visor, the game, and the action on the right. */
@Composable
internal fun ConsoleSlab(
    game: GameInfo?, isLast: Boolean, forceEn: Boolean, k: Float, focus: Modifier,
    onPlay: (GameInfo) -> Unit, library: List<GameInfo> = emptyList(), modifier: Modifier = Modifier,
    face: SlabFace? = null,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(20.dp * k)
    val running = game != null && MainActivityRuntime.currentGame.value?.uri == game.uri &&
        (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING || MainActivityRuntime.eState.value == com.armsx2.EmuState.PAUSED)
    // The CD's glass lid (owner, 18/12): ajar while browsing, open again when another game comes to the middle.
    val reduced = rememberReducedMotion()
    val lid = remember { CdLid() }
    CdLidMotion(lid, reduced)
    LaunchedEffect(game?.uri) { lid.open = true }
    val scope = rememberCoroutineScope()
    // Entering the game dives into the disc (owner, 22/12): where the tray and the panel are, the disc as it turns, and
    // its label read ahead once the shelf has settled.
    val angulo = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val lugar = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(2) }
    LaunchedEffect(game?.uri, reduced) {
        if (game == null || reduced) return@LaunchedEffect
        delay(500)
        withContext(Dispatchers.Default) { com.armsx2.ui.nexus.cena.CenaArte.disco(context, game).prepara() }
    }
    fun joga(g: GameInfo) {
        if (com.armsx2.ui.nexus.cena.Mergulho.voo.value != null) return
        com.armsx2.NexusSons.entrar()
        val arte = com.armsx2.ui.nexus.cena.CenaArte.discoPronto(g)
        val tray = lugar[0]?.takeIf { it.isAttached }; val panel = lugar[1]?.takeIf { it.isAttached }
        if (reduced || arte == null || tray == null || panel == null) { scope.launch { lid.closeAndWait(); onPlay(g) }; return }
        com.armsx2.NexusAmbient.theme(true, 300)
        lid.open = false
        val t = tray.positionInRoot(); val p = panel.positionInRoot()
        com.armsx2.ui.nexus.cena.Mergulho.comeca(com.armsx2.ui.nexus.cena.Mergulho.Voo(
            centro = Offset(t.x + tray.size.width / 2f, t.y + tray.size.height / 2f), u = tray.size.width / 99f,
            painel = androidx.compose.ui.geometry.Rect(p, Size(panel.size.width.toFloat(), panel.size.height.toFloat())),
            // The disc goes on at its own speed until the lid latches.
            arte = arte, angulo = angulo.floatValue + 0.04f * com.armsx2.ui.nexus.cena.Mergulho.IMP, abre = { onPlay(g) },
        ))
    }
    Box(
        // Same margins as the Library's panel (owner, 17/12, pj1).
        modifier.fillMaxWidth().padding(horizontal = 16.dp * k)
            .onGloballyPositioned { lugar[1] = it }
            .graphicsLayer { translationY = com.armsx2.ui.nexus.cena.Mergulho.trancoPainel() }
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            // Physical console (owner, editor v36): matte night-blue plastic with a chamfered edge — light on the top
            // edge, dark on the bottom one, a faint vertical grain — drawn once.
            .drawBehind { drawConsoleShell(20.dp.toPx() * k) }
            .border(1.dp, Brush.verticalGradient(listOf(Color(0xFF8CC0FF).copy(alpha = 0.22f), Color(0xFF8CC0FF).copy(alpha = 0.06f))), shape)
            .padding(16.dp * k),
    ) {
      // The app's own face everywhere on the console, never the phone's system font (owner, 14/12).
      // One interface face, IBM Plex Sans Condensed (owner, 19/12, item 2); Saira only for what is printed.
      androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = com.armsx2.ui.theme.NexusPlexCondensed, lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified)) {
        // A fixed height (owner, 13/12): the panel no longer grows with a two-line name and pushes the shelf around.
        // Without the play-time line (owner, 18/12, item 12): 208 instead of 226.
        Row(Modifier.fillMaxWidth().height(208.dp * k)) {
            // Left: the disc in its tray, the two memory card slots under it; on "Ver todos" there is no disc.
            // "Ver todos" (owner's choice "Pilha de capas", editor v14): three library cases fanned out, slots below.
            if (game == null && face == null) Box(Modifier.width(124.dp * k).fillMaxHeight()) {
                val pile = library.take(3)
                val fan = listOf(Triple(1, -12f, -18f), Triple(2, 12f, 18f), Triple(0, 0f, 0f))
                for ((idx, rot, dx) in fan) {
                    val g = pile.getOrNull(idx) ?: continue
                    // Seated on the panel (owner, 17/12, cq5): a tight contact shadow, a lit top edge, a fine glass rim.
                    Box(
                        Modifier.align(Alignment.Center).offset(x = dx.dp * k)
                            .graphicsLayer { rotationZ = rot; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1.2f) }
                            .width(66.dp * k).height(94.dp * k)
                            .drawBehind {
                                val d = 1.dp.toPx(); val r = 4.dp.toPx()
                                softShadow(0f, d, size.width, size.height + d, r, 1.5f * d, Color.Black.copy(alpha = 0.42f))
                                softShadow(4f * d, 9f * d, size.width - 4f * d, size.height + 1f * d, r, 10f * d, Color.Black.copy(alpha = 0.38f))
                                drawRoundRect(Color(0xFFC8DCFF).copy(alpha = 0.20f), Offset(-0.25f * d, -0.25f * d), Size(size.width + 0.5f * d, size.height + 0.5f * d), CornerRadius(r), style = Stroke(0.5f * d))
                            }
                            .clip(RoundedCornerShape(4.dp))
                            .drawWithContent {
                                drawContent()
                                val d = 1.dp.toPx()
                                drawRoundRect(Color(0xFFC8DCFF).copy(alpha = 0.10f), Offset(d / 2f, d / 2f), Size(size.width - d, size.height - d), CornerRadius(4.dp.toPx()), style = Stroke(d))
                                drawRect(Color(0xFFEAF2FF).copy(alpha = 0.30f), Offset.Zero, Size(size.width, d))
                            },
                    ) { GameCoverArt(g, Modifier.fillMaxSize(), whole = false) }
                }
                // No memory cards here (owner, 13/12): only the fanned cases, centred.
            } else
            Column(Modifier.width(124.dp * k).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = game != null || face != null,
                    enter = androidx.compose.animation.fadeIn(tween(200)) + androidx.compose.animation.scaleIn(tween(250), initialScale = 0.85f),
                    exit = androidx.compose.animation.fadeOut(tween(150)) + androidx.compose.animation.scaleOut(tween(200), targetScale = 0.85f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (game != null || face != null) DiscWithLid(game, 99.dp * k, lid, angulo, Modifier.onGloballyPositioned { lugar[0] = it })
                        Spacer(Modifier.height(14.dp * k))
                    }
                }
                if (game != null || face != null) MemoryBay(k)
            }
            // A moulded parting line between the compartments: the shell reads as one piece.
            // A printed groove (owner, 17/12, ps5): 3 dp, dark in the middle, faintly lit on both sides.
            Box(Modifier.width(16.dp * k).fillMaxHeight().padding(vertical = 6.dp * k).drawBehind {
                val w = 3.dp.toPx(); val x = size.width / 2f - w / 2f
                drawRect(Brush.horizontalGradient(0f to Color(0xFF8CC0FF).copy(alpha = 0.05f), 0.5f to Color.Black.copy(alpha = 0.5f), 1f to Color(0xFF8CC0FF).copy(alpha = 0.05f), startX = x, endX = x + w),
                    Offset(x, 0f), Size(w, size.height))
            })
            // Right: visor, the inserted game, the action at the bottom.
            Column(Modifier.weight(1f).fillMaxHeight()) {
              // The key is measured first and always whole; the screen takes what is left.
              // One screen for the clock and the game (owner, 21/12, "A, jogo em destaque").
              ConsoleScreen(
                  label = face?.label ?: when {
                      game == null -> str("nexus.home.collectionBand")
                      isLast -> str("nexus.home.continue")
                      else -> str("nexus.home.onShelf")
                  },
                  title = face?.title ?: (game?.displayTitle(forceEn) ?: str("nexus.home.library.count").replace("{n}", library.size.toString())).uppercase(),
                  // "9 jogos" stays on "Ver todos"; a game has no play-time line (owner, 18/12, item 12).
                  detail = if (game != null || face != null) null else str(if (library.size == 1) "nexus.library.gameOne" else "nexus.library.gameMany").replace("{n}", library.size.toString()),
                  k = k,
                  progress = face?.progress,
                  modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 4.dp * k),
              )
                Spacer(Modifier.height(6.dp * k))
                // The graphite key, the Library's too (owner, 17/12, pj4/pk1/pk2): 52 dp, a 13 dp play icon; on the Home it darkens
                // in place when pressed (item 7).
                GraphiteKey(
                    face?.key ?: when {
                        game == null -> str("nexus.home.openLibrary")
                        running -> str("nexus.home.backToGame")
                        isLast -> str("nexus.home.continueShort")
                        else -> str("nexus.home.playNow")
                    },
                    showPlay = if (face?.key != null) face.showPlay else game != null,
                    onClick = {
                        when {
                            face?.onKey != null -> face.onKey.invoke()
                            game == null -> UiNavigator.selectTab(MainTab.Library)
                            running -> com.armsx2.ui.WindowImpl.showLibrary.value = false
                            // The game opens only once the lid has finished closing (owner, 18/12) and the screen has dived in.
                            else -> joga(game)
                        }
                    },
                    modifier = focus.fillMaxWidth().padding(bottom = 3.dp * k),
                    k = k,
                    focus = Modifier.homeFocusRing(12.dp * k),
                    // The approved press (owner, 17/12, item 7, "luz que apaga") and the interface face (19/12).
                    lightPress = true,
                    fontFamily = com.armsx2.ui.theme.NexusPlexCondensed,
                )
            }
        }
    }
  }
}

/** The inserted game's disc in its tray under the glass lid; turns slowly and brakes to a stop while a game runs. */
@Composable
private fun DiscWithLid(game: GameInfo?, size: Dp, lid: CdLid, angle: androidx.compose.runtime.MutableFloatState, modifier: Modifier) {
    val spin = remember { FloatArray(2).also { it[1] = 40f } }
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
    LidTray(game, size, lid, { angle.floatValue }, modifier)
}

/** Two memory card slots (MC1/MC2). A card sits in a slot when its file exists; tapped, the Memory Card screen opens
 *  over the Home with the card flying into it (McOverlay). */
@Composable
private fun MemoryBay(k: Float) {
    val context = LocalContext.current
    val present by produceState(listOf(false, false)) {
        value = withContext(Dispatchers.IO) {
            // Owner's request (15/12): memory card 2 switched off in Sistema, once. The card file is kept; it can be
            // switched back on in Sistema › Memory cards.
            runCatching {
                val prefs = context.getSharedPreferences("ARMSX2", android.content.Context.MODE_PRIVATE)
                if (!prefs.getBoolean("nexus.mc2OffOnce", false)) {
                    val g = com.armsx2.config.ConfigStore.loadGlobal()
                    if (g.system.memoryCardSlot2Enabled) com.armsx2.config.ConfigStore.saveGlobal(g.copy(system = g.system.copy(memoryCardSlot2Enabled = false)))
                    prefs.edit().putBoolean("nexus.mc2OffOnce", true).apply()
                }
            }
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
        for (i in 0..1) SlotTile(i + 1, present[i], k, present)
    }
}

@Composable
private fun SlotTile(n: Int, present: Boolean, k: Float, presentAll: List<Boolean>) {
    // Vector PS2 memory card in a slot cut into the shell (owner, editor v46): seen in perspective, narrow where it
    // enters the slot and wide at the front; chamfered front-left corner, grip ridges, the "PS2 · MEMORY CARD" label
    // going in, a thickness band at the front. The mouth is wider than the card, so its side walls show; the upper
    // rim covers the card's back and shades it. Tapped, the card flies into the Memory Card screen (owner, 18/12 and
    // 19/12: the Giro no ar), and when it comes back it seats: 3 down and back, and the slot gives 1 px.
    val seat = remember { Animatable(0f) }
    val shake = remember { Animatable(0f) }
    val seatEvent = com.armsx2.ui.memorycards.McOverlay.seat.value
    LaunchedEffect(seatEvent) {
        if (seatEvent.slot != n) return@LaunchedEffect
        launch { shake.snapTo(0f); shake.animateTo(1f, tween(180, easing = androidx.compose.animation.core.CubicBezierEasing(0f, 0f, 0.58f, 1f))); shake.snapTo(0f) }
        seat.snapTo(0f)
        seat.animateTo(3f, tween(84, easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0.2f, 1f)))
        seat.animateTo(0f, tween(156, easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0f, 0.4f, 1f)))
    }
    val tm = androidx.compose.ui.text.rememberTextMeasurer()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(8.dp * k)
        Canvas(
            Modifier.width(58.dp * k).height(52.dp * k)
                .onGloballyPositioned { com.armsx2.ui.memorycards.McOverlay.slotBounds[n - 1] = it.boundsInRoot() }
                .graphicsLayer {
                    val p = shake.value
                    translationY = when {
                        p <= 0f || p >= 1f -> 0f
                        p < 0.35f -> p / 0.35f
                        p < 0.70f -> 1f - 1.4f * (p - 0.35f) / 0.35f
                        else -> -0.4f + 0.4f * (p - 0.70f) / 0.30f
                    } * density
                }
                .homeFocusRing(8.dp * k)
                .clickable {
                    com.armsx2.NexusSons.memoryCard()
                    com.armsx2.ui.memorycards.McOverlay.open(n, presentAll)
                },
        ) {
            val u = size.width / 58f            // one editor unit
            fun p(x: Float, y: Float) = Offset(x * u, y * u)
            // Seen straight on (owner, 17/12, mcf): a shallow slot mouth cut in the shell — black inside, a dark top rim,
            // a lit lower lip, short straight side walls.
            drawRoundRect(Brush.verticalGradient(listOf(Color.Black, Color(0xFF050B1C)), startY = 1.8f * u, endY = 6.8f * u), p(5.8f, 1.8f), Size(46.4f * u, 5f * u), CornerRadius(1.4f * u))
            drawLine(Color.Black.copy(alpha = 0.8f), p(5.8f, 1.6f), p(52.2f, 1.6f), 0.7f * u)
            drawLine(Color(0xFF8CC0FF).copy(alpha = 0.24f), p(6.2f, 7f), p(51.8f, 7f), 0.7f * u)
            drawLine(Color(0xFF8A9BBD).copy(alpha = 0.12f), p(6.3f, 2.4f), p(6.3f, 6.4f), 0.8f * u)
            drawLine(Color(0xFF8A9BBD).copy(alpha = 0.12f), p(51.7f, 2.4f), p(51.7f, 6.4f), 0.8f * u)
            // While its Memory Card screen is open the card is away from the slot (editor data-mcout).
            if (present && com.armsx2.ui.memorycards.McOverlay.homeOut.intValue != n) {
                // At rest the card stands out of the slot; when it seats it goes 3 in and back.
                val dy = (-12f + seat.value) * u
                clipRect(top = 3.6f * u) { translate(top = dy) { drawHomeMcCard(u, tm, shadow = true) } }
                // Inside the slot: the rim's shadow on the card, then the rim itself.
                drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.7f), 1f to Color.Transparent, startY = 3.4f * u, endY = 6.8f * u), p(10f, 3.4f), Size(38f * u, 3.4f * u))
                drawRoundRect(Color.Black, p(5.8f, 1.8f), Size(46.4f * u, 1.8f * u), CornerRadius(0.8f * u))
            }
        }
        Spacer(Modifier.height(3.dp * k))
        // Printed on the shell, with a small physical LED beside it.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.5f.dp * k).clip(CircleShape).background(Color(0xFF050B1C)).padding(0.75f.dp * k).clip(CircleShape)
                .background(if (present) Brush.radialGradient(listOf(Color(0xFFC8FFD0), Color(0xFF3EDB6A), Color(0xFF1F9A42))) else Brush.radialGradient(listOf(Color(0xFF1E2C50), Color(0xFF0A1430)))))
            Spacer(Modifier.width(5.dp * k))
            // Cut through the shell like the slot mouths above (owner, 21/12).
            CutLettering("MC$n", k)
        }
    }
}

/** Letters cut into the shell with the slot mouth's own drawing (owner, 21/12): black inside fading to the night
 *  blue, a dark upper rim and short side walls, and the lower lip catching the light. Saira Bold 14 sp. */
@Composable
private fun CutLettering(text: String, k: Float) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val size = with(density) { (14 * k).sp.toPx() }
    val unit = with(density) { 1.dp.toPx() } * k
    // The glyph outlines, with the label's .12em tracking, baseline at 0.
    val (glyphs, width, cap) = remember(text, size) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            typeface = context.resources.getFont(R.font.saira_bold)
            textSize = size
        }
        val all = android.graphics.Path()
        var x = 0f
        for ((i, c) in text.withIndex()) {
            val one = android.graphics.Path()
            paint.getTextPath(c.toString(), 0, 1, x, 0f, one)
            all.addPath(one)
            x += paint.measureText(c.toString()) + if (i < text.lastIndex) size * 0.12f else 0f
        }
        val m = android.graphics.Rect()
        paint.getTextBounds("M", 0, 1, m)
        Triple(all, x, m.height().toFloat())
    }
    Canvas(
        Modifier.width(with(density) { width.toDp() }).height(18.dp * k)
            .semantics { contentDescription = text },
    ) {
        val base = (this.size.height + cap) / 2f
        fun at(dx: Float, dy: Float) = android.graphics.Path(glyphs).apply { offset(dx, base + dy) }
        // The part of [a] outside [b]: the sliver an edge shows.
        fun edge(a: android.graphics.Path, b: android.graphics.Path) = android.graphics.Path().apply { op(a, b, android.graphics.Path.Op.DIFFERENCE) }.asComposePath()
        val hole = at(0f, 0f)
        drawPath(edge(at(0f, 1.15f * unit), hole), Color(0xFF46669A))
        drawPath(edge(at(0f, -0.45f * unit), hole), Color.Black.copy(alpha = 0.85f))
        for (dx in floatArrayOf(-0.3f * unit, 0.3f * unit)) drawPath(edge(at(dx, 0f), hole), Color(0xFF02050D).copy(alpha = 0.7f))
        drawPath(hole.asComposePath(), Brush.verticalGradient(0f to Color.Black, 0.45f to Color.Black, 1f to Color(0xFF050B1C), startY = base - cap, endY = base))
        for (dx in floatArrayOf(-0.45f * unit, 0.45f * unit)) drawPath(edge(hole, at(dx, 0f)), Color(0xFF8A9BBD).copy(alpha = 0.16f))
    }
}

/** The Home memory card's outline (units of the 58-wide slot canvas, card at rest before it is raised). */
internal fun homeMcCardFace(u: Float): Path = Path().apply {
    moveTo(10f * u, 3.6f * u); lineTo(48f * u, 3.6f * u); lineTo(48f * u, 40.5f * u); lineTo(12.6f * u, 40.5f * u); lineTo(10f * u, 37.9f * u); close()
}

/**
 * The Home memory card itself (graphite body, grain, label recess with PS2 · MEMORY CARD, six ridges), in units of the
 * 58-wide slot canvas. The Home slot draws it, and the Memory Card screen's flying card is this same drawing.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHomeMcCard(u: Float, tm: androidx.compose.ui.text.TextMeasurer, shadow: Boolean) {
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    val face = homeMcCardFace(u)
    // The shadow is the card's own outline, 1.3 down and softened: it moves with the card (only in the slot).
    if (shadow) drawIntoCanvas { c ->
        val sp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb((0.42f * 255).toInt(), 0, 0, 0)
            maskFilter = android.graphics.BlurMaskFilter(1.2f * u, android.graphics.BlurMaskFilter.Blur.NORMAL)
        }
        c.nativeCanvas.save(); c.nativeCanvas.translate(0f, 1.3f * u)
        c.nativeCanvas.drawPath(face.asAndroidPath(), sp)
        c.nativeCanvas.restore()
    }
    drawPath(face, Brush.verticalGradient(listOf(Color(0xFF2B2E35), Color(0xFF1D2025)), startY = 3.6f * u, endY = 40.5f * u))
    clipPath(face) {
        drawRect(Brush.linearGradient(0.25f to Color.Transparent, 0.42f to Color.White.copy(alpha = 0.05f), 0.60f to Color.Transparent,
            start = p(10f, 3.6f), end = p(48f, 40.5f)))
        var gs = 4271L
        fun g(): Float { gs = gs * 16807L % 2147483647L; return gs / 2147483647f }
        repeat(400) { drawRect(Color.Black.copy(alpha = 0.03f + g() * 0.03f), p(10f + g() * 38f, 3.6f + g() * 37f), Size((0.15f + g() * 0.15f) * u, (0.15f + g() * 0.15f) * u)) }
    }
    drawPath(face, Color.White.copy(alpha = 0.06f), style = Stroke(0.4f * u))
    drawLine(Color.White.copy(alpha = 0.10f), p(10f, 3.6f), p(48f, 3.6f), 0.4f * u)
    // Label recess in the body's colour, lightly bevelled.
    drawRect(Color(0xFF1A1D22), p(13.4f, 8f), Size(31.2f * u, 13f * u))
    drawLine(Color.Black.copy(alpha = 0.55f), p(13.4f, 8f), p(44.6f, 8f), 0.4f * u)
    drawLine(Color.White.copy(alpha = 0.08f), p(13.4f, 21f), p(44.6f, 21f), 0.4f * u)
    val t1 = tm.measure("PS2", TextStyle(fontSize = (5.4f * u / density).sp, fontWeight = FontWeight.SemiBold, letterSpacing = (0.5f * u / density).sp, color = Color(0xFFD6DEEC).copy(alpha = 0.80f), fontFamily = com.armsx2.ui.theme.NexusSaira))
    drawText(t1, topLeft = Offset(29f * u - t1.size.width / 2f, 16.6f * u - t1.size.height * 0.78f))
    val t2 = tm.measure("MEMORY CARD", TextStyle(fontSize = (1.7f * u / density).sp, fontWeight = FontWeight.Bold, letterSpacing = (0.25f * u / density).sp, color = Color(0xFFD6DEEC).copy(alpha = 0.40f), fontFamily = com.armsx2.ui.theme.NexusSaira))
    drawText(t2, topLeft = Offset(29f * u - t2.size.width / 2f, 19.7f * u - t2.size.height * 0.8f))
    for (r in 0..5) {
        val y = 25.5f + r * 2.1f
        drawLine(Brush.horizontalGradient(0f to Color.Transparent, 0.15f to Color.White.copy(alpha = 0.08f), 0.85f to Color.White.copy(alpha = 0.08f), 1f to Color.Transparent, startX = 15.2f * u, endX = 42.8f * u),
            p(15.2f, y), p(42.8f, y), 0.6f * u)
        drawLine(Brush.horizontalGradient(0f to Color.Transparent, 0.15f to Color.Black.copy(alpha = 0.25f), 0.85f to Color.Black.copy(alpha = 0.25f), 1f to Color.Transparent, startX = 15.2f * u, endX = 42.8f * u),
            p(15.2f, y + 0.6f), p(42.8f, y + 0.6f), 0.5f * u)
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
        val t = tm.measure("PS2", TextStyle(color = Color(0xFFC8DCFF), fontSize = (size.height * 0.2f / density).sp, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic))
        drawText(t, topLeft = Offset((size.width - t.size.width) / 2f, y(19f)))
    }
}

/** The light of the console screen: one colour and one glow for what matters, a dim one without glow for the rest. */
private val ScreenLit = Color(0xFFC8DCFF)
private val ScreenSoft = Color(0xFF7F93BC)

/** The console's screen (owner, 21/12, "A, jogo em destaque"): the time and date as a status line on top, a fine
 *  rule, then the label and the game's name on up to two lines. All in Saira, the face printed on the console.
 *  No battery or temperature (owner, 19/12, item 5). */
@Composable
private fun ConsoleScreen(label: String, title: String, detail: String?, k: Float, modifier: Modifier = Modifier, progress: Float? = null) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val time = remember(now) { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(now)) }
    val date = remember(now) { java.text.SimpleDateFormat("EEE · dd MMM", java.util.Locale.getDefault()).format(java.util.Date(now)).uppercase().replace(".", "") }
    val glow = with(LocalDensity.current) { Shadow(Color(0xFF4682E6).copy(alpha = 0.8f), Offset.Zero, 3.dp.toPx()) }
    val face = com.armsx2.ui.theme.NexusSaira
    val shape = RoundedCornerShape(12.dp * k)
    Column(
        // A real display (owner, editor v36): thick bezel, dark glass lit from inside, a fine pixel grid.
        modifier
            .border(1.dp, Color(0xFF050B1C), shape).padding(1.dp).border(2.dp, Color(0xFF1E2C50), shape).padding(2.dp).border(3.dp, Color(0xFF03070F), RoundedCornerShape(9.dp * k)).padding(3.dp)
            .clip(RoundedCornerShape(7.dp * k))
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(Color(0xFF121E3E), Color(0xFF02060F)), center = Offset(size.width / 2f, size.height * 1.2f), radius = size.width * 0.8f))
                drawRect(Brush.radialGradient(listOf(Color(0xFF3C8CFF).copy(alpha = 0.10f), Color.Transparent), radius = size.width * 0.6f))
            }
            .drawWithContent {
                drawContent()
                val step = 2.dp.toPx() / 2f * 2f
                var y = 0f; while (y < size.height) { drawLine(Color.Black.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), 1f); y += step }
                drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.05f), Color.Transparent), end = Offset(size.width * 0.5f, size.height)))
                // A soft diagonal reflection on the glass.
                drawRect(Brush.linearGradient(0f to Color.Transparent, 0.5f to Color.White.copy(alpha = 0.045f), 1f to Color.Transparent, start = Offset(size.width * 0.05f, 0f), end = Offset(size.width * 0.32f, size.height)))
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), endY = 8.dp.toPx()))
            }
            .padding(start = 12.dp * k, end = 12.dp * k, top = 8.dp * k, bottom = 6.dp * k),
    ) {
        // Sizes approved by the owner on 22/12: time 28, date 15, label 13. Every line sits in a box of fixed height,
        // because Saira's own line (1.57 em) is taller than the one asked for and pushed the name out of the screen.
        Row(Modifier.fillMaxWidth().height(28.dp * k), verticalAlignment = Alignment.CenterVertically) {
            Text(
                time, fontSize = (28 * k).sp, lineHeight = (28 * k).sp, fontWeight = FontWeight.Light, letterSpacing = (0.4f * k).sp, color = ScreenLit, maxLines = 1, softWrap = false,
                style = TextStyle(fontFamily = face, fontFeatureSettings = "tnum", shadow = glow),
                modifier = Modifier.weight(1f).wrapContentHeight(unbounded = true),
            )
            Text(date, fontSize = (15 * k).sp, lineHeight = (18 * k).sp, letterSpacing = (0.8f * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFF9DB0D6), maxLines = 1, softWrap = false,
                fontFamily = face, modifier = Modifier.wrapContentHeight(unbounded = true))
        }
        Spacer(Modifier.height(5.dp * k))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF243760)))
        // The label and the name share the rest, centred. The name takes the largest size that shows it whole:
        // one line at 28 to 24, else two at 21 to 17.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.CenterStart) {
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val density = LocalDensity.current
            val room = constraints.maxWidth
            fun nameStyle(size: Int) = TextStyle(
                fontFamily = face, fontWeight = FontWeight.Medium, fontSize = (size * k).sp, letterSpacing = (0.4f * k).sp,
                lineHeight = (size * (if (size >= 24) 1.15f else 1.2f) * k).sp, color = ScreenLit, shadow = glow,
            )
            val (size, lines) = remember(title, room, k, density) {
                fun wide(text: String, size: Int) = measurer.measure(text, nameStyle(size), softWrap = false, maxLines = 1).size.width
                val one = listOf(28, 26, 24).firstOrNull { wide(title, it) <= room }
                if (one != null) one to 1
                else (listOf(21, 20, 19, 18, 17).firstOrNull { size ->
                    title.split(' ').all { wide(it, size) <= room } &&
                        measurer.measure(title, nameStyle(size), constraints = androidx.compose.ui.unit.Constraints(maxWidth = room)).lineCount <= 2
                } ?: 17) to 2
            }
            Column(Modifier.fillMaxWidth()) {
                Text(label, fontSize = (13 * k).sp, lineHeight = (16 * k).sp, letterSpacing = (0.4f * k).sp, fontWeight = FontWeight.Medium, color = ScreenSoft, maxLines = 1, softWrap = false,
                    fontFamily = face, modifier = Modifier.height(16.dp * k).wrapContentHeight(unbounded = true))
                Spacer(Modifier.height(3.dp * k))
                Text(title, style = nameStyle(size), maxLines = lines, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().height((size * (if (size >= 24) 1.15f else 1.2f) * lines * k).dp).wrapContentHeight(unbounded = true))
                if (detail != null) Text(detail, fontSize = (13 * k).sp, lineHeight = (16 * k).sp, color = ScreenSoft, maxLines = 1, fontFamily = face,
                    modifier = Modifier.height(16.dp * k).wrapContentHeight(unbounded = true))
                if (progress != null) ProgressLights(progress, Modifier.padding(top = 9.dp * k).fillMaxWidth().height(5.dp * k))
            }
        }
    }
}

/** How far a game is, as a row of small lights set in the panel (Conquistas, owner 23/12). All lit and white when it is
 *  complete; at least one lit once it has begun, and never all of them before the end. */
@Composable
internal fun ProgressLights(progress: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val d = 1.dp.toPx()
        val n = maxOf(8, (size.width / (11f * d)).toInt())
        val gap = 2f * d
        val w = (size.width - gap * (n - 1)) / n
        val lit = when { progress >= 1f -> n; progress <= 0f -> 0; else -> (progress * n).toInt().coerceIn(1, n - 1) }
        drawRoundRect(Color(0xFF03070F), Offset(-2f * d, -2f * d), Size(size.width + 4f * d, size.height + 4f * d), CornerRadius(size.height / 2f + 1.6f * d))
        drawRect(Color(0xFF8CC0FF).copy(alpha = 0.14f), Offset(2f * d, size.height + 2f * d), Size(size.width - 4f * d, 0.7f * d))
        val on = if (progress >= 1f) Color(0xFFEAF2FF) else Color(0xFF8CC0FF)
        for (i in 0 until n) drawRoundRect(if (i < lit) on else Color(0xFF1E2C50), Offset(i * (w + gap), 0f), Size(w, size.height), CornerRadius(1.2f * d))
        if (lit > 0) drawRect(
            Brush.verticalGradient(0f to Color.Transparent, 0.5f to Color(0xFF3C8CFF).copy(alpha = 0.36f), 1f to Color.Transparent, startY = -5f * d, endY = size.height + 5f * d),
            Offset(0f, -5f * d), Size(lit * (w + gap) - gap, size.height + 10f * d), blendMode = androidx.compose.ui.graphics.BlendMode.Screen,
        )
    }
}
