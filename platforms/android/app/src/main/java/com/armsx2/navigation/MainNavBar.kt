package com.armsx2.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import com.armsx2.i18n.str
import com.armsx2.ui.common.padFocusRing
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Nexus2: bridge for the controller's L1/R1 to switch bar sections. Non-null only while the bar
 * is on screen; MainActivityRuntime's key router uses it only when the settings tabs are not
 * claiming L1/R1 and the library (not a running game) is in front.
 */
object MainTabsNav {
    @Volatile
    var cycle: ((Int) -> Unit)? = null
}

private data class TabSpec(
    val tab: MainTab, val labelKey: String,
    @DrawableRes val icon: Int, @DrawableRes val solid: Int, @DrawableRes val thin: Int,
    /** "Família azul" (owner's choice): each tab its own hue within the blue family. */
    val color: Color,
    val motion: Motion,
)

/** The short gesture each icon makes when it is chosen (owner's choice "microanimação de cada ícone"). */
private enum class Motion { Hop, Pop, Wiggle, Slide }

private val Tabs = listOf(
    TabSpec(MainTab.Home, "nexus.nav.home", R.drawable.ic_nx_home, R.drawable.ic_nx_home_solid, R.drawable.ic_nx_home_thin, Color(0xFF8CC0FF), Motion.Hop),
    TabSpec(MainTab.Library, "nexus.nav.games", R.drawable.ic_nx_games, R.drawable.ic_nx_games_solid, R.drawable.ic_nx_games_thin, Color(0xFF5FD0FF), Motion.Pop),
    // Memória left the bar (owner's choice, 11/12): the Memory Card screen (from the library's
    // drawer) now holds the saves, the save states and the backup.
    // Trophy and System redrawn in the same 2-unit stroke as the others (was a filled trophy).
    TabSpec(MainTab.Achievements, "nexus.nav.achievements", R.drawable.ic_nx_trophy, R.drawable.ic_nx_trophy_solid, R.drawable.ic_nx_trophy_thin, Color(0xFFC9DCFF), Motion.Wiggle),
    TabSpec(MainTab.Settings, "nexus.nav.system", R.drawable.ic_nx_system, R.drawable.ic_nx_system_solid, R.drawable.ic_nx_system_thin, Color(0xFFA99BFF), Motion.Slide),
)

private val Ink = Color(0xFFEAF2FF)
private val Idle = Color(0xFF8A9BBD)

/** Between the screen background and the card surface (#0E1220 in the Nexus2 dark theme), so the
 *  bar reads as its own layer without a border; follows whichever theme is active. */
@Composable
private fun barColor(): Color =
    androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface, 0.35f)

@Composable
private fun RegisterTabCycle(current: MainTab) {
    DisposableEffect(current) {
        MainTabsNav.cycle = { step ->
            val all = Tabs.map { it.tab }
            val next = all[(all.indexOf(current) + step + all.size) % all.size]
            UiNavigator.selectTab(next)
        }
        onDispose { MainTabsNav.cycle = null }
    }
}

/**
 * The selection animation (owner's choice "gota voando", clock/bar editor JphUEhiigajRJ2K59AeJXx, after a
 * frame-by-frame review of the reference video): the old icon's fill drains upward (120 ms); a drop flies
 * in an arc to the new tab with a tail of beads, stretching with its speed; on impact the icon fills with
 * its colour from where the drop entered (160 ms), four beads splash, a square halftone glows behind it and
 * settles dim (it stays as the selected mark), a ring of light runs through a dot grid above the bar, the
 * bar leans a little to that side, the icon makes its gesture and the phone ticks. ~1 s, only on a change;
 * nothing runs at rest. Animator duration scale 0 (reduce motion) → it simply switches.
 */
private class BarFx {
    val iconRoot = Array(Tabs.size) { Offset.Zero } // icon centres, root coordinates
    var barRoot = Offset.Zero                       // the bar's top-left, root coordinates
    fun cx(i: Int) = iconRoot[i].x - barRoot.x
    fun cy(i: Int) = iconRoot[i].y - barRoot.y
    var shown by mutableIntStateOf(-1)     // the tab whose icon is filled
    var drainIdx by mutableIntStateOf(-1)
    val drain = Animatable(0f)
    val reveal = Animatable(1f)
    val halo = Animatable(1f)
    val flight = Animatable(0f)
    var flying by mutableIntStateOf(0)
    var p0x = 0f; var p0y = 0f; var p1x = 0f; var p1y = 0f; var p2x = 0f; var p2y = 0f
    var flightColor = Color.White
    var clock by mutableLongStateOf(0L)
    var impactAt = -1L
    var impactX = 0f; var impactY = 0f; var impactColor = Color.White
    val splash = Array(4) { FloatArray(3) } // vx, vy, r
    val tilt = Animatable(0f)
    val gesture = Array(Tabs.size) { Animatable(0f) }
}

private fun bez(t: Float, a: Float, b: Float, c: Float): Float { val u = 1 - t; return u * u * a + 2 * u * t * b + t * t * c }

/**
 * Portrait: the dock (owner's prompt + editor v24 approval, 13/12, after a reference video): a floating rounded
 * bar of night-blue glass with a thin border and a soft shadow, the same four tabs. Idle icons are thin strokes;
 * the chosen one fills with blue from the bottom up (260 ms) and grows 8 %, its name turns light. A short blue
 * line on the bar's top edge follows the chosen tab: its leading end goes first (240 ms) and the trailing end
 * catches up (400 ms), so it stretches and settles without ever disappearing. Only the drawing changes; the
 * navigation is the same. Animator duration scale 0 (reduce motion) → it simply switches.
 */
@Composable
fun MainBottomBar(current: MainTab, modifier: Modifier = Modifier, compact: Boolean = false) {
    RegisterTabCycle(current)
    val context = LocalContext.current
    val idx = Tabs.indexOfFirst { it.tab == current }.coerceAtLeast(0)
    // The indicator's two ends, as tab positions (0..n-1).
    val lead = remember { Animatable(idx.toFloat()) }
    val trail = remember { Animatable(idx.toFloat()) }
    LaunchedEffect(idx) {
        val still = runCatching {
            android.provider.Settings.Global.getFloat(context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
        val t = idx.toFloat()
        if (still) { lead.snapTo(t); trail.snapTo(t); return@LaunchedEffect }
        val ease = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
        coroutineScope {
            launch { lead.animateTo(t, tween(240, easing = ease)) }
            launch { trail.animateTo(t, tween(400, easing = ease)) }
        }
    }
    // Part of the console (owner, editor v36): the bar is the shell's lower edge, not a floating dock — full width,
    // a lit seam on top, an inner shadow under it, names printed in caps.
    val shape = androidx.compose.ui.graphics.RectangleShape
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E1830), Color(0xFF08101F))))
            .drawBehind {
                drawLine(Color(0xFF1E2D52), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                drawLine(Color(0xFFAAC8FF).copy(alpha = 0.10f), Offset(0f, 1.dp.toPx()), Offset(size.width, 1.dp.toPx()), 1.dp.toPx())
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), startY = 2.dp.toPx(), endY = 10.dp.toPx()))
            }
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(horizontal = if (compact) 72.dp else 8.dp, vertical = if (compact) 2.dp else 4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(if (compact) 52.dp else 64.dp)
                .clip(shape)
                .drawWithContent {
                    drawContent()
                    // The indicator on the top edge, centred on the tab(s) it spans.
                    val pad = 6.dp.toPx()
                    val cw = (size.width - 2 * pad) / Tabs.size
                    fun centre(p: Float) = pad + (p + 0.5f) * cw
                    val half = 11.dp.toPx()
                    val a = centre(minOf(lead.value, trail.value)) - half
                    val b = centre(maxOf(lead.value, trail.value)) + half
                    drawRoundRect(Color(0xFF8CC0FF), Offset(a, 2.dp.toPx()), androidx.compose.ui.geometry.Size(b - a, 3.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(1.5f.dp.toPx()))
                }
                .padding(horizontal = 6.dp),
        ) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Tabs.forEach { spec ->
                    DockItem(spec, selected = spec.tab == current, compact = compact, modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun DockItem(spec: TabSpec, selected: Boolean, compact: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val fill by animateFloatAsState(if (selected) 1f else 0f, tween(260, easing = CubicBezierEasing(0.3f, 0.7f, 0.2f, 1f)), label = "fill")
    val grow by animateFloatAsState(if (selected) 1.08f else 1f, tween(220, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)), label = "grow")
    val pressScale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.6f, stiffness = 800f), label = "press")
    val label by androidx.compose.animation.animateColorAsState(if (selected) Ink else Idle, tween(200), label = "label")
    Column(
        modifier
            .padFocusRing(shape)
            .clip(shape)
            .selectable(
                selected = selected,
                role = Role.Tab,
                interactionSource = press,
                indication = null,
                onClick = { if (!selected) UiNavigator.selectTab(spec.tab) },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(24.dp).graphicsLayer { val s = grow * pressScale; scaleX = s; scaleY = s }) {
            // Thin stroke at rest, fading out as the fill rises.
            if (fill < 0.999f) Icon(painterResource(spec.thin), contentDescription = null, tint = Idle.copy(alpha = 1f - fill), modifier = Modifier.size(24.dp))
            // The filled icon, revealed from the bottom up.
            if (fill > 0.001f) Icon(
                painterResource(spec.solid), contentDescription = null, tint = Color(0xFF8CC0FF),
                modifier = Modifier.size(24.dp).drawWithContent {
                    clipRect(top = size.height * (1f - fill)) { this@drawWithContent.drawContent() }
                },
            )
        }
        run {
            Spacer(Modifier.height(if (compact) 2.dp else 5.dp))
            Text(
                str(spec.labelKey).uppercase(),
                color = label,
                fontSize = 9.5.sp,
                letterSpacing = 1.5.sp,
                style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, -1f), 0f)),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The flying drop, the splash and the ripple of light above the bar (drawn in bar coordinates). */
private fun DrawScope.drawBarFx(fx: BarFx) {
    val dp = density
    // Ripple: a ring through a dot grid in a 200 dp band above the bar.
    if (fx.impactAt >= 0) {
        val a = (fx.clock - fx.impactAt) / 650f
        if (a in 0f..1f) {
            val r = 420 * dp * (1 - (1 - a).pow(3))
            val band = 200 * dp
            val step = 10 * dp
            var y = -band
            while (y < 0f) {
                var x = step / 2f
                val fadeTop = ((y + band) / (80 * dp)).coerceIn(0f, 1f)
                while (x < size.width) {
                    val d = hypot(x - fx.impactX, y - fx.impactY)
                    val k = (d - r) / (28 * dp)
                    val alpha = 0.45f * exp(-k * k) * sqrt(1 - a) * fadeTop
                    if (alpha > 0.02f) drawCircle(fx.impactColor.copy(alpha = alpha), 1.2f * dp, Offset(x, y))
                    x += step
                }
                y += step
            }
        }
        // Splash beads.
        val st = (fx.clock - fx.impactAt) / 1000f
        if (st in 0f..0.32f) for (b in fx.splash) {
            val x = fx.impactX + b[0] * dp * st
            val yy = fx.impactY - 6 * dp + b[1] * dp * st + 0.5f * 900f * dp * st * st
            drawCircle(fx.impactColor.copy(alpha = 1 - st / 0.32f), b[2] * dp, Offset(x, yy))
        }
    }
    // The drop and its tail.
    if (fx.flying == 1) {
        val t = fx.flight.value
        fun at(tt: Float) = Offset(bez(tt, fx.p0x, fx.p1x, fx.p2x), bez(tt, fx.p0y, fx.p1y, fx.p2y))
        for (k in 6 downTo 1) {
            val tt = t - 0.04f * k
            if (tt < 0f) continue
            drawCircle(fx.flightColor.copy(alpha = (1 - 0.14f * k).coerceAtLeast(0f)), 4 * dp * (1 - 0.13f * k), at(tt))
        }
        val h = at(t); val h2 = at(max(0f, t - 0.02f))
        val vx = h.x - h2.x; val vy = h.y - h2.y
        val v = hypot(vx, vy)
        val stretch = 1 + 1.6f * (v / (12 * dp)).coerceIn(0f, 1f)
        translate(h.x, h.y) {
            rotateRad(atan2(vy, vx), Offset.Zero) {
                scale(stretch, 1f / sqrt(stretch), Offset.Zero) {
                    drawCircle(fx.flightColor.copy(alpha = 0.35f), 6.5f * dp, Offset.Zero)
                    drawCircle(fx.flightColor, 4 * dp, Offset.Zero)
                }
            }
        }
    }
}

/** Landscape / wide screens: the same sections as a rail on the start edge. */
@Composable
fun MainSideRail(current: MainTab, modifier: Modifier = Modifier) {
    RegisterTabCycle(current)
    Column(
        modifier
            .fillMaxHeight()
            .background(barColor())
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .width(88.dp)
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Tabs.forEach { spec ->
            TabItem(spec, selected = spec.tab == current, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Seeded, uneven square halftone (the reference's dot patch): 15 × 15 dots on a 60 dp square. */
private val HALFTONE: List<FloatArray> = run {
    var sd = 9301L * 3 + 49297L
    fun rnd(): Float { sd = sd * 16807L % 2147483647L; return sd / 2147483647f }
    buildList {
        for (y in 0 until 15) for (x in 0 until 15) {
            val f = 1f - max(kotlin.math.abs(x - 7) / 7.5f, kotlin.math.abs(y - 7) / 7.5f)
            if (f < 0.04f) continue
            val r = (0.4f + 1.1f * f) * (1 + (rnd() - 0.5f) * 0.7f)
            add(floatArrayOf(x * 4f + 2f - 30f, y * 4f + 2f - 30f, r, 0.25f + 0.75f * f))
        }
    }
}

@Composable
private fun TabItem(
    spec: TabSpec, selected: Boolean, modifier: Modifier = Modifier, compact: Boolean = false,
    fx: BarFx? = null, index: Int = 0, onIconPlaced: (Offset) -> Unit = {},
) {
    val shape = RoundedCornerShape(16.dp)
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.6f, stiffness = 800f), label = "press")
    Column(
        modifier
            .heightIn(min = if (compact) 46.dp else 56.dp)
            .padFocusRing(shape)
            .clip(shape)
            .selectable(
                selected = selected,
                role = Role.Tab,
                interactionSource = press,
                indication = null,
                onClick = { if (!selected) UiNavigator.selectTab(spec.tab) },
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(if (compact) 3.dp else 7.dp))
        Box(
            Modifier.size(width = 56.dp, height = if (compact) 24.dp else 28.dp)
                .onGloballyPositioned { c -> onIconPlaced(c.positionInRoot() + Offset(c.size.width / 2f, c.size.height / 2f)) }
                // The halftone behind the selected icon: grows and glows on impact, then stays dim.
                .drawBehind {
                    if (fx != null && fx.shown == index) {
                        val p = fx.halo.value
                        val (a, s) = if (p < 0.23f) (0.9f * p / 0.23f) to (0.6f + 0.4f * p / 0.23f)
                        else { val q = (p - 0.23f) / 0.77f; (0.9f - 0.62f * q) to (1f - 0.37f * q) }
                        val u = density * s
                        for (d in HALFTONE) drawCircle(spec.color.copy(alpha = d[3] * a), d[2] * u, Offset(center.x + d[0] * u, center.y + d[1] * u))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val g = fx?.gesture?.get(index)
            Box(
                Modifier.size(24.dp).graphicsLayer {
                    scaleX = pressScale; scaleY = pressScale
                    val p = g?.value ?: 0f
                    if (p in 0.001f..0.999f) when (spec.motion) {
                        Motion.Hop -> translationY = -4f * density * sin(PI.toFloat() * p)
                        Motion.Pop -> { val k = 1f - 0.3f * sin(PI.toFloat() * p); scaleX *= k; scaleY *= k }
                        Motion.Wiggle -> { rotationZ = 10f * sin(2f * PI.toFloat() * p) * (1f - p); transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.85f) }
                        Motion.Slide -> translationX = 3f * density * sin(2f * PI.toFloat() * p) * (1f - p)
                    }
                },
            ) {
                Icon(painterResource(spec.icon), contentDescription = null, tint = if (selected) Ink else Idle, modifier = Modifier.size(24.dp))
                if (fx != null) {
                    // The solid fill: revealed from the top-centre on impact; on the old tab, drained upward.
                    val showFill = fx.shown == index || fx.drainIdx == index
                    if (showFill) Icon(
                        painterResource(spec.solid), contentDescription = null, tint = spec.color,
                        modifier = Modifier.size(24.dp).drawWithContent {
                            if (fx.drainIdx == index) {
                                clipRect(bottom = size.height * (1f - fx.drain.value)) { this@drawWithContent.drawContent() }
                            } else {
                                val r = fx.reveal.value * hypot(size.width, size.height) * 1.1f
                                clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(size.width / 2f, 0f), r)) }) { this@drawWithContent.drawContent() }
                            }
                        },
                    )
                } else if (selected) {
                    Icon(painterResource(spec.solid), contentDescription = null, tint = spec.color.copy(alpha = 0.9f), modifier = Modifier.size(24.dp))
                }
            }
        }
        Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
        Text(
            str(spec.labelKey),
            color = if (selected) Ink else Idle,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
