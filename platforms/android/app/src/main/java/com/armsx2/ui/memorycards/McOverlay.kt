package com.armsx2.ui.memorycards

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.armsx2.ui.home.drawHomeMcCard
import com.armsx2.ui.home.homeMcCardFace

/** What the Home asked for when MC1 or MC2 was tapped: the slot (0 or 1), which slots hold a card, and where its card is. */
internal data class McOpenRequest(val slot: Int, val present: List<Boolean>, val source: Rect?)

/** The card has gone back into Home slot [slot] (1 or 2): the Home plays its seat. [tick] makes each one new. */
data class McSeat(val slot: Int, val tick: Int)

/**
 * The Memory Card screen opened from the Início (owner, 18/12 "abrir direto no cartão" and the Giro no ar). It is
 * drawn over everything, the Início staying under it, so the card can fly from the Home slot into the console and the
 * screen can open in a circle born at that slot. The Home reads [homeOut] (its card is away) and [seat] (its card came
 * back) and nothing else; the screen itself is the same [MemoryCardScreen] as from any other place.
 */
object McOverlay {
    internal val request: MutableState<McOpenRequest?> = mutableStateOf(null)
    /** Home slot (1 or 2) whose card is out of the Home while the screen is open; 0 when none. */
    val homeOut = mutableIntStateOf(0)
    val seat = mutableStateOf(McSeat(0, 0))
    /** Where each Home slot is drawn (its 58 x 52 canvas), in root pixels: the flight starts and ends there. */
    val slotBounds = arrayOfNulls<Rect>(2)

    /** The open screen's Voltar, for the pad's B (the touch Back goes through BackHandler). */
    internal var onBack: (() -> Unit)? = null
    fun isOpen(): Boolean = request.value != null
    fun back() { onBack?.invoke() }

    /** For the editor x app test only: the editor's phone has a 32 dp status bar that the test window does not. */
    internal var testStatusTop: Float? = null

    /** MC[n] of the Início was tapped. */
    fun open(n: Int, present: List<Boolean>) {
        if (request.value != null) return
        request.value = McOpenRequest(n - 1, present, slotBounds[n - 1])
    }
}

/** Mounted once above the app's screens and bar (AppNavigation): shows the screen while it is open. */
@Composable
fun MemoryCardOverlayHost() {
    val req = McOverlay.request.value ?: return
    // Something on the screen opened another page (the save states, the settings): the screen gives way to it.
    if (com.armsx2.navigation.UiNavigator.route.value != com.armsx2.navigation.AppRoute.Home) {
        LaunchedEffect(Unit) { McOverlay.request.value = null; McOverlay.homeOut.intValue = 0 }
        return
    }
    key(req) { McOverlayScreen(req) }
}

/** The flight's keyframes for the Home card in [src] (root px of the 58 x 52 canvas) landing on slot [slot]. */
internal class McFlight(src: Rect, g: McGeom, slot: Int, d: Float) {
    /** One editor unit of the Home card: the canvas is 58 units wide. */
    val u = src.width / 58f
    val left = src.left
    val top = src.top
    /** The card's centre (the editor's transform-origin): units x 10..48, y 3.6..40.5, raised 12 at rest. */
    val ox = left + 29f * u
    val oy = top + (3.6f + 40.5f) / 2f * u - 12f * u
    val t0 = FlyPose.Rest
    val t1: FlyPose
    val tm: FlyPose
    val t2: FlyPose
    init {
        val gw = 38f * u; val gh = 36.9f * u
        val s = g.outW * d / gw
        val sy = g.outH * d / (gh * kotlin.math.cos(Math.toRadians(28.0)).toFloat())
        val dx = g.outCx(slot) * d - ox; val dy = g.outCy * d - oy
        val sm = (1f + s) / 2f
        t1 = FlyPose(dx * 0.06f, -22f * d + dy * 0.03f, 0f, 0f, -4f, 1.2f, 1.2f)
        tm = FlyPose(dx * 0.6f, dy * 0.6f, 8f, 180f, -6f, sm, sm)
        t2 = FlyPose(dx, dy, 28f, 360f, 0f, s, sy)
    }
    /** Editor openMC: jumps, turns a whole turn in the air and lands at the seated card's lean (600 ms). */
    fun opening() = listOf(FlyKey(0f, t0, McEase.cb(0.2f, 0f, 0.2f, 1f)), FlyKey(0.16f, t1, McEase.cb(0.3f, 0f, 0.4f, 1f)),
        FlyKey(0.55f, tm, McEase.cb(0.2f, 0f, 0.2f, 1f)), FlyKey(1f, t2))
    /** Editor closeMC: the same turn backwards to the Home slot (600 ms, owner 19/12 01:24). */
    fun closing() = listOf(FlyKey(0f, t2, McEase.cb(0.4f, 0f, 0.8f, 1f)), FlyKey(0.45f, tm, McEase.cb(0.2f, 0f, 0.6f, 1f)),
        FlyKey(0.84f, t1, McEase.cb(0.2f, 0f, 0.2f, 1f)), FlyKey(1f, t0))
    /** Voltar during the opening flight: straight back from where the card is (340 ms, owner 19/12 00:38). */
    fun back(from: FlyPose) = listOf(FlyKey(0f, from, McEase.cb(0.3f, 0f, 0.2f, 1f)), FlyKey(1f, t0))
}

@Composable
private fun McOverlayScreen(req: McOpenRequest) {
    val reduced = com.armsx2.ui.home.rememberReducedMotion()
    val motion = remember { McMotion(reduced) }
    val density = LocalDensity.current
    val d = density.density
    var origin by remember { mutableStateOf<Offset?>(null) }
    var flight by remember { mutableStateOf<McFlight?>(null) }
    // Nothing is drawn until the opening has started, so the finished screen never shows for a frame first.
    var started by remember { mutableStateOf(false) }
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { if (origin == null) origin = it.positionInRoot() }) {
        val g = McGeom(maxWidth.value, McOverlay.testStatusTop ?: with(density) { WindowInsets.statusBars.getTop(this).toDp().value })
        fun local(r: Rect?): Rect? = r?.let { val o = origin ?: Offset.Zero; it.translate(-o.x, -o.y) }

        // Start the opening once this layer knows where it is.
        LaunchedEffect(origin != null) {
            if (origin == null) return@LaunchedEffect
            val src = local(req.source)
            val f = if (!reduced && src != null && req.present[req.slot]) McFlight(src, g, req.slot, d) else null
            flight = f
            when {
                reduced -> { motion.openStill(req.slot, req.present); McOverlay.homeOut.intValue = req.slot + 1 }
                f != null -> { motion.openFly(req.slot, f.opening(), req.present); McOverlay.homeOut.intValue = req.slot + 1 }
                else -> motion.openPlain(req.slot, req.present)
            }
            started = true
        }
        if (!started) return@BoxWithConstraints
        // Switching cards on the screen: the Home slot whose card is away follows the open card.
        val sel = motion.selected
        LaunchedEffect(sel) { if (McOverlay.homeOut.intValue != 0) McOverlay.homeOut.intValue = sel + 1 }
        McClock(motion) {
            // The card is back in the Home slot: the Home shows it again and plays its seat.
            val slot = motion.selected + 1
            McOverlay.homeOut.intValue = 0
            if (motion.kind == McMotion.Kind.CloseFly) McOverlay.seat.value = McSeat(slot, McOverlay.seat.value.tick + 1)
            McOverlay.request.value = null
        }

        val close: () -> Unit = close@{
            if (motion.closing()) return@close
            val slot = motion.selected
            val src = local(McOverlay.slotBounds[slot])
            val now = flight
            if (reduced || src == null || now == null) { motion.closePlain(); return@close }
            // The Home may have moved its slot since: fly back to where it is now.
            val f = McFlight(src, g, slot, d)
            val mid = if (motion.kind == McMotion.Kind.OpenFly && motion.now < 700f) motion.flyPose() else null
            flight = f
            motion.closeFly(if (mid != null) f.back(mid) else f.closing(), mid != null, motion.circleR() ?: 1150f)
        }
        BackHandler { close() }
        androidx.compose.runtime.DisposableEffect(Unit) {
            McOverlay.onBack = close
            onDispose { if (McOverlay.onBack === close) McOverlay.onBack = null }
        }

        // The screen, opened in a circle from the slot while the card flies.
        Box(
            Modifier.fillMaxSize().drawWithContent {
                val r = motion.circleR()
                val f = flight
                if (r == null || f == null) drawContent()
                else clipPath(Path().apply { addOval(Rect(Offset(f.ox, f.oy), r * d)) }) { this@drawWithContent.drawContent() }
            },
        ) {
            MemoryCardScreen(onBack = close, motion = motion, startSlot = req.slot)
        }

        // The flying card (editor #mcfly): the Home card itself, both faces, with the editor's 3D transform.
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = motion.flyAlpha() }) {
            val f = flight ?: return@Canvas
            val pose = motion.flyPose() ?: return@Canvas
            val m = android.graphics.Matrix().apply { setValues(flyMatrix(pose, f.ox, f.oy, 700f * d)) }
            drawContext.canvas.nativeCanvas.save()
            drawContext.canvas.nativeCanvas.concat(m)
            translate(f.left, f.top - 12f * f.u) {
                if (pose.front) {
                    // drop-shadow(0 8px 10px rgba(0,0,0,.4)) on the face only, as the editor's front.
                    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb(102, 0, 0, 0)
                        maskFilter = android.graphics.BlurMaskFilter(8.7f * d, android.graphics.BlurMaskFilter.Blur.NORMAL)
                    }
                    drawContext.canvas.nativeCanvas.save()
                    drawContext.canvas.nativeCanvas.translate(0f, 8f * d)
                    drawContext.canvas.nativeCanvas.drawPath(homeMcCardFace(f.u).asAndroidPath(), p)
                    drawContext.canvas.nativeCanvas.restore()
                }
                drawHomeMcCard(f.u, measurer, shadow = false)
            }
            drawContext.canvas.nativeCanvas.restore()
        }
    }
}

/** Runs [motion]'s clock one frame at a time while a scene plays; calls [onClosed] when a closing scene is over. */
@Composable
internal fun McClock(motion: McMotion, onClosed: () -> Unit = {}) {
    LaunchedEffect(motion.version) {
        if (motion.version == 0) return@LaunchedEffect
        var start = -1L
        var closedFired = false
        while (true) {
            withFrameMillis { ms -> if (start < 0) start = ms; motion.now = (ms - start).toFloat() }
            if (motion.closing() && !closedFired && motion.now >= motion.seatAt) { closedFired = true; onClosed() }
            if (motion.now >= motion.endAt()) break
        }
    }
}

