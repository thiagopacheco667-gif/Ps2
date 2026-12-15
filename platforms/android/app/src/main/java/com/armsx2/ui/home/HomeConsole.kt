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
private val Dim = Color(0xFF7686A6)

/** Ink printed on the shell: a dark lip above, a faint light catch below. */
private val Printed = TextStyle(fontFamily = com.armsx2.ui.theme.NexusInter, shadow = Shadow(Color.Black.copy(alpha = 0.75f), Offset(0f, -1.5f), 0f))

/** The console shell: matte night-blue plastic, a soft highlight at the top-left, a faint vertical grain and a
 *  chamfered edge (light top lip, dark bottom lip). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawConsoleShell(radius: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF121D38), Color(0xFF0A1328), Color(0xFF08101F))))
    drawRect(Brush.radialGradient(listOf(Color(0xFF8CAADC).copy(alpha = 0.10f), Color.Transparent), center = Offset(size.width * 0.3f, 0f), radius = size.width * 0.9f))
    var x = 0f; val step = 3.dp.toPx()
    while (x < size.width) { drawLine(Color.White.copy(alpha = 0.012f), Offset(x, 0f), Offset(x, size.height), 1f); x += step }
    drawRoundRect(Color(0xFFAAC8FF).copy(alpha = 0.16f), Offset(1f, 1f), Size(size.width - 2f, size.height - 2f), CornerRadius(radius), style = Stroke(1.dp.toPx()), blendMode = androidx.compose.ui.graphics.BlendMode.SrcOver)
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
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1830), Color(0xFF0A1328))))
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), endY = 8.dp.toPx()))
            }
            .border(1.dp, Color(0xFF1A2848), shape)
            .padding(horizontal = 18.dp * k),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(str("nexus.home.shelf").uppercase(), fontSize = (10 * k).sp, letterSpacing = (2.2 * k).sp, fontWeight = FontWeight.Medium, color = Color(0xFF6F8FC0), maxLines = 1, style = Printed)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(str("nexus.home.library.count").replace("{n}", games.size.toString()), fontSize = (24 * k).sp, fontWeight = FontWeight.Light, letterSpacing = (1 * k).sp, color = Color(0xFFD9E4F5), maxLines = 1, style = Printed)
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
    val greet = str(when { hour < 5 -> "nexus.home.greet.dawn"; hour < 12 -> "nexus.home.greet.morning"; hour < 18 -> "nexus.home.greet.afternoon"; else -> "nexus.home.greet.evening" })
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "brandLine")
    val ph = t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(3200, easing = androidx.compose.animation.core.LinearEasing)), label = "ph")
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(greet.uppercase(), fontSize = (11 * k).sp, letterSpacing = (3.7f * k).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF7FB3FF), maxLines = 1,
            fontFamily = com.armsx2.ui.theme.NexusInter, modifier = Modifier.padding(start = (3.7f * k).dp))
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append("NEXUS"); pushStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFF8CC0FF))); append("2"); pop()
            },
            fontSize = (32 * k).sp, lineHeight = (36 * k).sp, letterSpacing = (10.2f * k).sp, fontWeight = FontWeight.ExtraLight, color = Ink, maxLines = 1, softWrap = false,
            fontFamily = com.armsx2.ui.theme.NexusInter, modifier = Modifier.padding(start = (10.2f * k).dp, top = 6.dp * k),
        )
        // The light (owner, editor v57, after his reference): a hot point crosses left → right, swelling in the middle
        // with a soft halo and a faint reflection; the line exists only where the light has passed — a trail that
        // fades behind it and drains off the end before the next pass.
        // The drawing area is wider and taller than the line (owner, 15/12: the halo was being cut at the edges).
        Box(Modifier.padding(top = 6.dp * k).width(210.dp * k).height(30.dp * k), contentAlignment = Alignment.Center) {
        Canvas(Modifier.requiredSize(390.dp * k, 70.dp * k).graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
            val lx = 90.dp.toPx() * k
            val w = 210.dp.toPx() * k; val cy = 35.dp.toPx() * k; val v = ph.value
            translate(left = lx) {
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
        // "Pronto para jogar?" lit by the light (owner's choice, editor v86): a white band sweeps it in step with the point.
        Text(str("nexus.home.ready"), fontSize = (17 * k).sp, fontWeight = FontWeight.Light, color = Color(0xFF9FB0CC), maxLines = 1,
            fontFamily = com.armsx2.ui.theme.NexusInter,
            modifier = Modifier.padding(top = 12.dp * k)
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val v = ph.value
                    fun ease(x: Float) = if (x < 0.5f) 2f * x * x else 1f - (-2f * x + 2f).let { it * it } / 2f
                    val band = size.width * 0.6f
                    val c = -band / 2f + (size.width + band) * 0.92f * ease((v / 0.74f).coerceAtMost(1f))
                    val a = when { v < 0.06f -> v / 0.06f; v < 0.62f -> 1f; v < 0.82f -> 1f - (v - 0.62f) / 0.2f; else -> 0f }
                    if (a > 0f) drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.5f to Color.White.copy(alpha = a), 1f to Color.Transparent, startX = c - band / 2f, endX = c + band / 2f),
                        blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop)
                })
    }
}

/** The console front: disc + memory card bay on the left; clock visor, the game, and the action on the right. */
@Composable
internal fun ConsoleSlab(
    game: GameInfo?, isLast: Boolean, forceEn: Boolean, k: Float, focus: Modifier,
    onPlay: (GameInfo) -> Unit, library: List<GameInfo> = emptyList(), modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(20.dp * k)
    val running = game != null && MainActivityRuntime.currentGame.value?.uri == game.uri &&
        (MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING || MainActivityRuntime.eState.value == com.armsx2.EmuState.PAUSED)
    PlayTime.revision.value
    Box(
        modifier.fillMaxWidth().padding(horizontal = 18.dp * k)
            .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            // Physical console (owner, editor v36): matte night-blue plastic with a chamfered edge — light on the top
            // edge, dark on the bottom one, a faint vertical grain — drawn once.
            .drawBehind { drawConsoleShell(20.dp.toPx() * k) }
            .border(1.dp, Brush.verticalGradient(listOf(Color(0xFF8CC0FF).copy(alpha = 0.22f), Color(0xFF8CC0FF).copy(alpha = 0.06f))), shape)
            .padding(16.dp * k),
    ) {
      // The app's own face (Inter) everywhere on the console, never the phone's system font (owner, 14/12).
      androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalTextStyle provides androidx.compose.material3.LocalTextStyle.current.copy(fontFamily = com.armsx2.ui.theme.NexusInter)) {
        // A fixed height (owner, 13/12): the panel no longer grows with a two-line name and pushes the shelf around.
        Row(Modifier.fillMaxWidth().height(256.dp * k)) {
            // Left: the disc in its tray, the two memory card slots under it; on "Ver todos" there is no disc.
            // "Ver todos" (owner's choice "Pilha de capas", editor v14): three library cases fanned out, slots below.
            if (game == null) Box(Modifier.width(124.dp * k).fillMaxHeight()) {
                val pile = library.take(3)
                val fan = listOf(Triple(1, -12f, -18f), Triple(2, 12f, 18f), Triple(0, 0f, 0f))
                for ((idx, rot, dx) in fan) {
                    val g = pile.getOrNull(idx) ?: continue
                    Box(
                        Modifier.align(Alignment.Center).offset(x = dx.dp * k)
                            .graphicsLayer { rotationZ = rot }
                            .width(66.dp * k).height(94.dp * k)
                            .shadow(8.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp))
                            .border(1.dp, Blue.copy(alpha = 0.18f), RoundedCornerShape(4.dp)),
                    ) { GameCoverArt(g, Modifier.fillMaxSize(), whole = false) }
                }
                // No memory cards here (owner, 13/12): only the fanned cases, centred.
            } else
            Column(Modifier.width(124.dp * k).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = game != null,
                    enter = androidx.compose.animation.fadeIn(tween(200)) + androidx.compose.animation.scaleIn(tween(250), initialScale = 0.85f),
                    exit = androidx.compose.animation.fadeOut(tween(150)) + androidx.compose.animation.scaleOut(tween(200), targetScale = 0.85f),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        DiscTray(game, 99.dp * k)
                        Spacer(Modifier.height(14.dp * k))
                    }
                }
                if (game != null) MemoryBay(k)
            }
            // A moulded parting line between the compartments: the shell reads as one piece.
            Box(Modifier.width(16.dp * k).fillMaxHeight().padding(vertical = 6.dp * k).drawBehind {
                drawLine(Color.Black.copy(alpha = 0.55f), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1.dp.toPx())
                drawLine(Color(0xFFAAC8FF).copy(alpha = 0.08f), Offset(size.width / 2f + 1.dp.toPx(), 0f), Offset(size.width / 2f + 1.dp.toPx(), size.height), 1.dp.toPx())
            })
            // Right: visor, the inserted game, the action at the bottom.
            Column(Modifier.weight(1f).fillMaxHeight()) {
                ClockVisor(k)
                Spacer(Modifier.height(14.dp * k))
                Text(
                    (if (game == null) str("nexus.home.collectionBand") else if (isLast) str("nexus.home.continue") else str("nexus.home.onShelf")).uppercase(),
                    fontSize = (11 * k).sp, letterSpacing = (2.75f * k).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF6F8FC0), maxLines = 1,
                    style = Printed,
                )
                Text(
                    (game?.displayTitle(forceEn) ?: str("nexus.home.library.count").replace("{n}", library.size.toString())).uppercase(),
                    // Silk-screened on the shell: caps, wide tracking, ink with a faint grain and a lip of shadow.
                    // Printed in IBM Plex Sans Condensed (owner's choice in editor v66): medium, moderate tracking, light grey ink.
                    fontSize = (20 * k).sp, lineHeight = (24 * k).sp, fontWeight = FontWeight.Medium, letterSpacing = (1.2f * k).sp, color = Color(0xFFE3E9F3),
                    style = Printed.copy(fontFamily = com.armsx2.ui.theme.NexusPlexCondensed, shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, -1f), 0f)),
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
                if (meta.isNotEmpty()) Text(meta.uppercase(), fontSize = (10.5f * k).sp, letterSpacing = (0.6f * k).sp, color = Color(0xFF7F93B8), style = Printed, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp * k))
                Spacer(Modifier.weight(1f).heightIn(min = 14.dp * k))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // A mechanical key (owner, editor v36): a cap on a darker base; it sinks when pressed.
                    val pill = RoundedCornerShape(10.dp * k)
                    val keySrc = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val down by keySrc.collectIsPressedAsState()
                    val press by androidx.compose.animation.core.animateFloatAsState(if (down) 1f else 0f, tween(80), label = "key")
                    Row(
                        focus.weight(1f).height(56.dp * k)
                            // A key seated in an even recess of the shell (owner, 14/12: centred, not lifted): dark well,
                            // light lower lip; the cap sinks (scales down a hair and darkens) when pressed.
                            .drawBehind {
                                drawRoundRect(Color(0xFF04080F), cornerRadius = CornerRadius(13.dp.toPx() * k))
                                drawRoundRect(Color(0xFFAAC8FF).copy(alpha = 0.14f), Offset(2f, 2f), Size(size.width - 4f, size.height - 4f), CornerRadius(12.dp.toPx() * k), style = Stroke(1f))
                            }
                            .padding(4.dp * k)
                            .graphicsLayer { val s = 1f - 0.03f * press; scaleX = s; scaleY = s }
                            .shadow((3f * (1f - press)).dp, pill, ambientColor = Color.Black, spotColor = Color.Black)
                            .padFocusRing(pill).clip(pill)
                            // Graphite key (owner's choice 1, editor v66): dark blue cap, light blue text, a lit top lip.
                            .background(Brush.verticalGradient(listOf(Color(0xFF2A3756), Color(0xFF1A2440), Color(0xFF141C34))))
                            .border(1.dp, Brush.verticalGradient(listOf(Color(0xFFC8DCFF).copy(alpha = 0.22f), Color.Transparent)), pill)
                            .drawWithContent { drawContent(); if (press > 0f) drawRect(Color.Black.copy(alpha = 0.12f * press)) }
                            .clickable(interactionSource = keySrc, indication = null) {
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
                            Icon(painterResource(R.drawable.ic_nx_play), null, tint = Color(0xFFCFE0FF), modifier = Modifier.size(18.dp * k))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            when {
                                game == null -> str("nexus.home.openLibrary")
                                running -> str("nexus.home.backToGame")
                                isLast -> str("nexus.home.continueShort")
                                else -> str("nexus.home.playNow")
                            },
                            fontSize = (18 * k).sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCFE0FF), maxLines = 1, softWrap = false,
                        )
                    }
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
            // A round cavity sunk into the shell: deep inner shadow, a brushed-metal rim, light on its lower lip.
            val r = this.size.minDimension / 2f
            // A dark cavity, like the PS2 tray (owner, editor v57): no decorative ring; depth comes from the hole itself.
            drawCircle(Brush.radialGradient(0f to Color(0xFF0B1428), 0.86f to Color(0xFF0A1326), 0.95f to Color(0xFF060C1A), 1f to Color(0xFF03060D), radius = r), r)
            drawCircle(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), endY = this.size.height * 0.22f), r)
            val wi = 1.5f.dp.toPx()
            drawArc(Color(0xFF8CB4F0).copy(alpha = 0.24f), -20f, 130f, false, topLeft = Offset(wi, wi), size = Size(this.size.width - 2f * wi, this.size.height - 2f * wi), style = Stroke(2.dp.toPx()))
            drawArc(Color(0xFFAAC8FF).copy(alpha = 0.10f), 25f, 130f, false, topLeft = Offset(0f, 1.dp.toPx()), size = this.size, style = Stroke(1.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) {
        if (game != null) {
            val d = size - 6.dp
            // Contact shadow pulled down-right, as in the editor (soft, small).
            Canvas(Modifier.size(d).offset(1.5f.dp, 2.dp)) { drawCircle(Brush.radialGradient(0.85f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent, radius = this.size.minDimension / 2f)) }
            com.armsx2.ui.nexus.NexusDisc(game, d, { angle.floatValue }, trayStyle = true)
        }
    }
}

/** Two memory card slots (MC1/MC2). A card sits in a slot when its file exists; it drops in when the Home
 *  opens and rises out of the slot when tapped, then the Memory Card screen opens. */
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
        for (i in 0..1) SlotTile(i + 1, present[i], k)
    }
}

@Composable
private fun SlotTile(n: Int, present: Boolean, k: Float) {
    val scope = rememberCoroutineScope()
    // Vector PS2 memory card in a slot cut into the shell (owner, editor v46): seen in perspective, narrow where it
    // enters the slot and wide at the front; chamfered front-left corner, grip ridges, the "PS2 · MEMORY CARD" label
    // going in, a thickness band at the front. The mouth is wider than the card, so its side walls show; the upper
    // rim covers the card's back and shades it. Tapped, the card slides out a little and the Memory Card screen opens.
    val out = remember { Animatable(0f) }
    val tm = androidx.compose.ui.text.rememberTextMeasurer()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val shape = RoundedCornerShape(8.dp * k)
        Canvas(
            Modifier.width(58.dp * k).height(52.dp * k).padFocusRing(shape)
                .clickable {
                    com.armsx2.MenuSfx.play(com.armsx2.MenuSfx.Event.SELECT)
                    scope.launch {
                        if (present) out.animateTo(1f, tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                        delay(60)
                        UiNavigator.openFrom(AppRoute.MemoryCardManager())
                        if (present) out.animateTo(0f, tween(220))
                    }
                },
        ) {
            val u = size.width / 58f            // one editor unit
            fun p(x: Float, y: Float) = Offset(x * u, y * u)
            // The mouth: a little wider and taller than the card (owner, editor v84), so its inner walls show on
            // both sides and the card reads as seated inside the console.
            drawRoundRect(Brush.verticalGradient(listOf(Color.Black, Color(0xFF050A15)), startY = 1.8f * u, endY = 10.2f * u), p(5.8f, 1.8f), Size(46.4f * u, 8.4f * u), CornerRadius(1.6f * u))
            drawLine(Color.Black.copy(alpha = 0.8f), p(5.8f, 1.6f), p(52.2f, 1.6f), 0.7f * u)
            drawLine(Color(0xFFAAC8FF).copy(alpha = 0.24f), p(6f, 10.4f), p(52f, 10.4f), 0.7f * u)
            drawLine(Color(0xFF7896D2).copy(alpha = 0.12f), p(6.4f, 2.4f), p(8.6f, 10f), 1.2f * u)
            drawLine(Color(0xFF7896D2).copy(alpha = 0.12f), p(51.6f, 2.4f), p(49.4f, 10f), 1.2f * u)
            if (present) {
                // At rest about half of the card is out (the "PS2" just peeks from the slot's shadow); tapped, it slides
                // out until "PS2" shows whole, its back still inside the slot (owner, editor v58).
                val dy = (-12f + 12f * out.value) * u
                // Contact shadow on the shell, outside the slot's clip (editor v84): two soft ellipses that follow the
                // card and spread as it comes out.
                run {
                    val sy = dy; val ss = 0.92f + 0.18f * out.value; val sa = 0.85f + 0.15f * out.value
                    val piv = Offset(30f * u, 47f * u + sy)
                    withTransform({ scale(ss, ss, pivot = piv) }) {
                        fun ell(cx: Float, cy: Float, rx: Float, ry: Float, a: Float) {
                            val c = Offset(cx * u, cy * u + sy)
                            withTransform({ scale(1f, ry / rx, pivot = c) }) {
                                drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f * a * sa), Color.Transparent), center = c, radius = rx * u), rx * u, c)
                            }
                        }
                        ell(30.5f, 48.2f, 23f, 2.6f, 1f); ell(31.5f, 49.4f, 25f, 3.6f, 0.45f)
                    }
                }
                clipRect(top = 2.2f * u) { translate(top = dy) {
                    // Right side in shade; the left side wall, dark to lit.
                    drawPath(Path().apply { moveTo(52.6f * u, 40f * u); lineTo(48.4f * u, 3.6f * u); lineTo(49.8f * u, 3.6f * u); lineTo(54f * u, 40f * u); close() }, Color.Black.copy(alpha = 0.25f))
                    drawPath(Path().apply { moveTo(9.6f * u, 3.6f * u); lineTo(6.2f * u, 36.4f * u); lineTo(5.2f * u, 37.2f * u); lineTo(8.8f * u, 3.6f * u); close() },
                        Brush.horizontalGradient(listOf(Color(0xFF050608), Color(0xFF1A1C21)), startX = 5.2f * u, endX = 9.6f * u))
                    // Front thickness band.
                    drawPath(Path().apply { moveTo(6.2f * u, 40f * u); lineTo(52.6f * u, 40f * u); lineTo(52.6f * u, 45.2f * u); quadraticBezierTo(52.6f * u, 46.2f * u, 51.6f * u, 46.2f * u); lineTo(10f * u, 46.2f * u); lineTo(6.2f * u, 43.2f * u); close() },
                        Brush.horizontalGradient(listOf(Color(0xFF16181D), Color(0xFF0A0B0E)), startX = 6.2f * u, endX = 52.6f * u))
                    drawRect(Color.White.copy(alpha = 0.10f), p(6.2f, 40f), Size(46.4f * u, 1.2f * u))
                    // Top face, chamfered at the front-left.
                    val face = Path().apply { moveTo(9.6f * u, 3.6f * u); lineTo(48.4f * u, 3.6f * u); lineTo(52.6f * u, 40f * u); lineTo(10.4f * u, 40f * u); lineTo(6.2f * u, 36.4f * u); close() }
                    drawPath(face, Brush.verticalGradient(0f to Color(0xFF15171B), 0.55f to Color(0xFF25282E), 1f to Color(0xFF2E3138), startY = 3.6f * u, endY = 40f * u))
                    drawPath(face, Color.White.copy(alpha = 0.10f), style = Stroke(0.5f * u))
                    // Plastic grain over the whole face (the editor's noise filter): fine dark specks, fixed pattern.
                    clipPath(face) {
                        var gs = 4271L
                        fun g(): Float { gs = gs * 16807L % 2147483647L; return gs / 2147483647f }
                        repeat(900) { drawRect(Color.Black.copy(alpha = 0.10f + g() * 0.25f), p(6f + g() * 47f, 3.6f + g() * 36.4f), Size((0.25f + g() * 0.3f) * u, (0.25f + g() * 0.3f) * u)) }
                    }
                    // Label recess with PS2 · MEMORY CARD, its edges bevelled: dark top and left, a light lower lip.
                    val lab = Path().apply { moveTo(12.6f * u, 8f * u); lineTo(45.6f * u, 8f * u); lineTo(46.6f * u, 22f * u); lineTo(11.8f * u, 22f * u); close() }
                    drawPath(lab, Color(0xFF0B0C0F))
                    drawLine(Color.Black.copy(alpha = 0.8f), p(12.6f, 8f), p(45.6f, 8f), 0.6f * u)
                    drawLine(Color.White.copy(alpha = 0.12f), p(11.8f, 22f), p(46.6f, 22f), 0.4f * u)
                    drawLine(Color.Black.copy(alpha = 0.5f), p(12.6f, 8f), p(11.8f, 22f), 0.4f * u)
                    // A finer face (owner, 15/12): Saira, semibold, upright and lightly spaced.
                    val t1 = tm.measure("PS2", TextStyle(fontSize = (5.6f * u / density).sp, fontWeight = FontWeight.SemiBold, letterSpacing = (0.5f * u / density).sp, color = Color(0xFFD6DEEC).copy(alpha = 0.82f), fontFamily = com.armsx2.ui.theme.NexusSaira))
                    drawText(t1, topLeft = Offset(29.2f * u - t1.size.width / 2f, 17.2f * u - t1.size.height * 0.78f))
                    val t2 = tm.measure("MEMORY CARD", TextStyle(fontSize = (1.8f * u / density).sp, fontWeight = FontWeight.Bold, letterSpacing = (0.25f * u / density).sp, color = Color(0xFFD6DEEC).copy(alpha = 0.38f), fontFamily = com.armsx2.ui.theme.NexusInter))
                    drawText(t2, topLeft = Offset(29f * u - t2.size.width / 2f, 20.6f * u - t2.size.height * 0.8f))
                    // Worn by time but still readable (owner, 15/12): the ink thins towards the edges of the label (where a
                    // thumb rubs), a few small rubbed spots, fine specks and two faint scratches — never across a whole letter.
                    run {
                        val ink = Color(0xFF0B0C0F)
                        var sd = 9173L
                        fun rnd(): Float { sd = sd * 16807L % 2147483647L; return sd / 2147483647f }
                        drawRect(Brush.horizontalGradient(0f to ink.copy(alpha = 0.55f), 0.18f to Color.Transparent, 0.82f to Color.Transparent, 1f to ink.copy(alpha = 0.55f), startX = 13f * u, endX = 45f * u), p(13f, 9f), Size(32f * u, 12.5f * u))
                        repeat(9) {
                            val px = 20f + rnd() * 18f; val py = 11.5f + rnd() * 8f
                            withTransform({ rotate(rnd() * 180f, p(px, py)); scale(1f, 0.3f + rnd() * 0.3f, pivot = p(px, py)) }) {
                                drawCircle(ink.copy(alpha = 0.35f + rnd() * 0.3f), (0.35f + rnd() * 0.6f) * u, p(px, py))
                            }
                        }
                        repeat(55) { drawCircle(ink.copy(alpha = 0.35f + rnd() * 0.4f), (0.08f + rnd() * 0.18f) * u, p(18f + rnd() * 22f, 10.5f + rnd() * 11f)) }
                        drawLine(ink.copy(alpha = 0.55f), p(15f, 12.8f), p(29f, 11.8f), 0.25f * u)
                        drawLine(ink.copy(alpha = 0.5f), p(27f, 19.2f), p(43f, 18.2f), 0.25f * u)
                        drawLine(ink.copy(alpha = 0.5f), p(16f, 20.2f), p(22f, 19.9f), 0.25f * u)
                    }
                    // Grip ridges.
                    for (r in 0..5) {
                        val y = 25.5f + r * 2.2f; val l = 13.2f - r * 0.13f; val rr = 45.4f + r * 0.13f
                        drawLine(Color.White.copy(alpha = 0.17f - r * 0.012f), p(l, y), p(rr, y), 0.8f * u)
                        drawLine(Color.Black.copy(alpha = 0.5f), p(l, y + 0.8f), p(rr, y + 0.8f), 0.5f * u)
                    }
                    drawLine(Color.White.copy(alpha = 0.18f), p(6.2f, 36.4f), p(10.4f, 40f), 0.5f * u)
                    // Lit left edge, faint right edge.
                    drawLine(Color.White.copy(alpha = 0.20f), p(9.6f, 3.6f), p(6.2f, 36.4f), 0.5f * u)
                    drawLine(Color.White.copy(alpha = 0.04f), p(48.4f, 3.6f), p(52.6f, 40f), 0.5f * u)
                } }
                // Inside the slot: the upper rim's shadow on the card, and the rim itself over its back edge.
                drawPath(Path().apply { moveTo(9.6f * u, 3.6f * u); lineTo(48.4f * u, 3.6f * u); lineTo(49.5f * u, 11.4f * u); lineTo(9f * u, 11.4f * u); close() },
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.92f), 0.55f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent, startY = 3.6f * u, endY = 11.4f * u))
                drawRoundRect(Color.Black, p(5.8f, 1.8f), Size(46.4f * u, 1.8f * u), CornerRadius(0.8f * u))
            }
        }
        Spacer(Modifier.height(3.dp * k))
        // Printed on the shell, with a small physical LED beside it.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(5.5f.dp * k).clip(CircleShape).background(Color(0xFF050A16)).padding(0.75f.dp * k).clip(CircleShape)
                .background(if (present) Brush.radialGradient(listOf(Color(0xFFC8FFD0), Color(0xFF3EDB6A), Color(0xFF1F9A42))) else Brush.radialGradient(listOf(Color(0xFF2A3346), Color(0xFF141A26)))))
            Spacer(Modifier.width(5.dp * k))
            // Engraved into the shell (owner, editor v66): dark recessed letters with a light catch on their lower lip.
            Text("MC$n", fontSize = (9.5f * k).sp, letterSpacing = (1.9f * k).sp, fontWeight = FontWeight.Bold, color = Color(0xFF5C6E92), maxLines = 1,
                style = TextStyle(fontFamily = com.armsx2.ui.theme.NexusInter, shadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, -1f), 0f)))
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
    val shape = RoundedCornerShape(12.dp * k)
    Row(
        // A real display (owner, editor v36): thick bezel, dark glass lit from inside, a fine pixel grid.
        Modifier.fillMaxWidth()
            .border(1.dp, Color(0xFF050A16), shape).padding(1.dp).border(2.dp, Color(0xFF22345A), shape).padding(2.dp).border(3.dp, Color(0xFF03070F), RoundedCornerShape(9.dp * k)).padding(3.dp)
            .clip(RoundedCornerShape(7.dp * k))
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(Color(0xFF0B1A3A), Color(0xFF02060F)), center = Offset(size.width / 2f, size.height * 1.2f), radius = size.width * 0.8f))
                drawRect(Brush.radialGradient(listOf(Color(0xFF5090FF).copy(alpha = 0.10f), Color.Transparent), radius = size.width * 0.6f))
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
            .padding(horizontal = 12.dp * k, vertical = 8.dp * k),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            time, fontSize = (36 * k).sp, lineHeight = (38 * k).sp, fontWeight = FontWeight.Light, letterSpacing = (1 * k).sp, color = Color(0xFFCFE3FF), maxLines = 1, softWrap = false,
            style = TextStyle(fontFamily = com.armsx2.ui.theme.NexusInter, shadow = Shadow(Color(0xFF78B4FF).copy(alpha = 0.75f), Offset.Zero, 14f)), modifier = Modifier.weight(1f),
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(date, fontSize = (10.5f * k).sp, letterSpacing = (1.2f * k).sp, fontWeight = FontWeight.Normal, color = Color(0xFF8FA6CC), maxLines = 1, softWrap = false)
            battery?.let { (p, c) -> Text("$p% · $c °C", fontSize = (11 * k).sp, color = Dim, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 2.dp)) }
        }
    }
}
