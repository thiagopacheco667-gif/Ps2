package com.armsx2.ui.memorycards

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.cos
import kotlin.math.sin

/*
 * The Memory Card screen's motion, as the approved editor runs it ("Nexus 2: editor com as 9 melhorias de design",
 * 19/12; script copied in tools/nexus_visual_compare/editor-inicio.html, functions openMC / closeMC). Every value here
 * is a pure function of the time since the current scene started, so the screen, the flying card and the test that
 * photographs keyframes all read the same numbers. Times are milliseconds; lengths are editor pixels (= dp) unless
 * a name says px.
 */

internal object McEase {
    /** CSS "ease", the default of a CSS transition. */
    val Ease: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
    /** CSS "ease-out". */
    val EaseOut: Easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)
    val Linear: Easing = LinearEasing
    fun cb(a: Float, b: Float, c: Float, d: Float): Easing = CubicBezierEasing(a, b, c, d)
}

/** Progress (0..1) of a transition that starts at [start] and lasts [dur]. */
internal fun seg(t: Float, start: Float, dur: Float, e: Easing = McEase.Linear): Float =
    if (dur <= 0f) (if (t >= start) 1f else 0f) else e.transform(((t - start) / dur).coerceIn(0f, 1f))

/**
 * The flying card's transform, written like the editor's: translate(x, y) perspective(700px) rotateX(a) rotateY(b)
 * rotateZ(z) scale(sx, sy), around the card's centre. Angles in degrees; x and y in px of the screen.
 */
internal data class FlyPose(val x: Float, val y: Float, val a: Float, val b: Float, val z: Float, val sx: Float, val sy: Float) {
    fun lerp(o: FlyPose, f: Float) = FlyPose(
        x + (o.x - x) * f, y + (o.y - y) * f, a + (o.a - a) * f, b + (o.b - b) * f, z + (o.z - z) * f,
        sx + (o.sx - sx) * f, sy + (o.sy - sy) * f,
    )

    /** The card shows its face (true) or its back (false): the editor drops the face's shadow on the back. */
    val front: Boolean get() = cos(Math.toRadians(a.toDouble())) * cos(Math.toRadians(b.toDouble())) >= 0.0

    companion object { val Rest = FlyPose(0f, 0f, 0f, 0f, 0f, 1f, 1f) }
}

/** One keyframe of the flight; [easing] runs the segment that starts here (as a WAAPI keyframe's easing). */
internal class FlyKey(val at: Float, val pose: FlyPose, val easing: Easing = McEase.Linear)

internal fun keyframes(keys: List<FlyKey>, p: Float): FlyPose {
    if (p <= keys.first().at) return keys.first().pose
    for (i in 0 until keys.size - 1) {
        val a = keys[i]; val b = keys[i + 1]
        if (p <= b.at) return a.pose.lerp(b.pose, a.easing.transform(((p - a.at) / (b.at - a.at)).coerceIn(0f, 1f)))
    }
    return keys.last().pose
}

/**
 * The 3 x 3 matrix (android.graphics.Matrix order) that the editor's CSS transform gives to points of the card's plane:
 * T(origin + translate) · perspective(d) · rotateX · rotateY · rotateZ · scale · T(-origin). Exact for a flat card, so
 * the app's flight is the editor's flight, perspective included.
 */
internal fun flyMatrix(p: FlyPose, ox: Float, oy: Float, d: Float): FloatArray {
    fun mul(a: DoubleArray, b: DoubleArray): DoubleArray {
        val r = DoubleArray(16)
        for (i in 0..3) for (j in 0..3) { var s = 0.0; for (k in 0..3) s += a[i * 4 + k] * b[k * 4 + j]; r[i * 4 + j] = s }
        return r
    }
    fun id() = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0)
    fun tr(x: Double, y: Double) = id().also { it[3] = x; it[7] = y }
    val ra = Math.toRadians(p.a.toDouble()); val rb = Math.toRadians(p.b.toDouble()); val rz = Math.toRadians(p.z.toDouble())
    val persp = id().also { it[14] = -1.0 / d }
    val rx = doubleArrayOf(1.0, 0.0, 0.0, 0.0, 0.0, cos(ra), -sin(ra), 0.0, 0.0, sin(ra), cos(ra), 0.0, 0.0, 0.0, 0.0, 1.0)
    val ry = doubleArrayOf(cos(rb), 0.0, sin(rb), 0.0, 0.0, 1.0, 0.0, 0.0, -sin(rb), 0.0, cos(rb), 0.0, 0.0, 0.0, 0.0, 1.0)
    val rzm = doubleArrayOf(cos(rz), -sin(rz), 0.0, 0.0, sin(rz), cos(rz), 0.0, 0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 0.0, 1.0)
    val sc = id().also { it[0] = p.sx.toDouble(); it[5] = p.sy.toDouble() }
    var m = tr((ox + p.x).toDouble(), (oy + p.y).toDouble())
    for (n in listOf(persp, rx, ry, rzm, sc, tr(-ox.toDouble(), -oy.toDouble()))) m = mul(m, n)
    val w = m[15]
    return floatArrayOf(
        (m[0] / w).toFloat(), (m[1] / w).toFloat(), (m[3] / w).toFloat(),
        (m[4] / w).toFloat(), (m[5] / w).toFloat(), (m[7] / w).toFloat(),
        (m[12] / w).toFloat(), (m[13] / w).toFloat(), 1f,
    )
}

/** Which picture of the card each slot shows, with the editor's cross-fades between pictures (-1 = no card). */
internal class McTrack(initial: Int) {
    private class Ev(val at: Float, val frame: Int, val fade: Float)
    private val evs = mutableListOf(Ev(Float.NEGATIVE_INFINITY, initial, 0f))
    fun set(at: Float, frame: Int, fade: Float = 0f) { evs.removeAll { it.at >= at && it.at != Float.NEGATIVE_INFINITY }; evs += Ev(at, frame, fade) }
    /** frame(i) of the editor, stepped one picture every [step] ms (its run(a, b, step)). */
    fun run(at: Float, from: Int, to: Int, step: Float) {
        val d = if (from < to) 1 else -1
        var i = from; var k = 0
        while (true) { set(at + k * step, i); if (i == to) break; i += d; k++ }
    }
    /** (previous picture, current picture, how far the current one has faded in). */
    fun at(t: Float): Triple<Int, Int, Float> {
        var k = 0
        for (i in evs.indices) if (evs[i].at <= t) k = i
        val e = evs[k]
        val prev = if (k > 0) evs[k - 1].frame else e.frame
        return Triple(prev, e.frame, if (e.fade <= 0f) 1f else ((t - e.at) / e.fade).coerceIn(0f, 1f))
    }
    fun last(): Int = evs.last().frame
}

/**
 * Timeline of the screen. [now] is the scene clock (ms since the scene started), set every frame by the host; all
 * other values are read from it. A scene is the opening (with or without the flight), a tap on a slot, or the closing.
 */
internal class McMotion(val reduced: Boolean) {
    enum class Kind { Idle, OpenFly, OpenPlain, OpenStill, Wiggle, Switch, CloseFly, ClosePlain, Settled }

    var now by mutableFloatStateOf(0f)
    /** Bumped when a scene starts, so the host restarts its clock. */
    var version by mutableIntStateOf(0)
        private set
    /** Idle until the opening starts: nothing shows before it (no flash of the finished screen). */
    var kind by mutableStateOf(Kind.Idle)
        private set
    /** Slot (0 or 1) whose card the screen shows. */
    var selected by mutableIntStateOf(0)
        private set
    val tracks = arrayOf(McTrack(0), McTrack(0))

    // Flight (OpenFly / CloseFly): screen geometry in px, set by the host before the scene starts.
    var flyKeys: List<FlyKey> = emptyList()
    var flyDur = 600f
    var circleFrom = 16f
    var circleTo = 1150f
    var circleDur = 620f
    var circleEase: Easing = McEase.cb(0.45f, 0f, 0.15f, 1f)
    /** When the overlay goes away and the Home card takes its place again (closing scenes). */
    var seatAt = 600f
    var hideAt = 560f
    private var riseFrom = floatArrayOf(1f, 1f, 1f)
    private var guideFrom = 1f
    private var ledFrom = 1f
    private var stageAlphaFrom = 1f

    private fun start(k: Kind) { kind = k; now = 0f; version++ }

    /** Opening with the Giro no ar (owner, 18/12 09:55 and 19/12): the card leaves the Home slot and lands in slot [slot]. */
    fun openFly(slot: Int, keys: List<FlyKey>, present: List<Boolean>) {
        selected = slot
        for (i in 0..1) tracks[i] = McTrack(if (present[i]) 0 else -1)
        tracks[slot] = McTrack(-1).also { it.set(560f, 5, 120f); it.set(700f, 6, 80f); it.set(810f, 5, 130f) }
        flyKeys = keys; flyDur = 600f
        circleFrom = 16f; circleTo = 1150f; circleDur = 620f; circleEase = McEase.cb(0.45f, 0f, 0.15f, 1f)
        start(Kind.OpenFly)
    }

    /** Opening without a card to fly (the editor's path with no flight): the card slides out of the slot. */
    fun openPlain(slot: Int, present: List<Boolean>) {
        if (reduced) { openStill(slot, present); return }
        selected = slot
        for (i in 0..1) tracks[i] = McTrack(if (present[i]) 0 else -1)
        if (present[slot]) tracks[slot].run(200f, 1, 5, 60f)
        start(Kind.OpenPlain)
    }

    /** Animations reduced: the screen is there at once, the card already out (owner, item 8). */
    fun openStill(slot: Int, present: List<Boolean>) {
        selected = slot
        for (i in 0..1) tracks[i] = McTrack(if (present[i]) (if (i == slot) 5 else 0) else -1)
        start(Kind.OpenStill)
    }

    /** A tap on the open card: it goes a little way in and comes back (editor: run(5, 3, 50), then run(3, 5, 50)). */
    fun wiggle() {
        if (!settled() || tracks[selected].last() != 5) return
        tracks[selected] = McTrack(5).also { it.run(0f, 5, 3, 50f); it.run(160f, 3, 5, 50f) }
        start(Kind.Wiggle)
    }

    /** A tap on the other slot's card: this one goes in, that one comes out, and the panel shows it. */
    fun switchTo(slot: Int) {
        if (!settled() || slot == selected) return
        val from = selected
        tracks[from] = McTrack(tracks[from].last()).also { it.run(0f, tracks[from].last().coerceAtLeast(0), 0, 50f) }
        tracks[slot] = McTrack(0).also { if (reduced) it.set(0f, 5) else it.run(200f, 0, 5, 50f) }
        switchFrom = from
        selected = slot
        start(Kind.Switch)
    }
    private var switchFrom = 0
    /** The panel shows the new card once the old one is in (or at once with animations reduced). */
    fun panelSlot(): Int = if (kind == Kind.Switch && !reduced && now < 200f) switchFrom else selected

    /**
     * Closing. With a flight the card flies back to the Home slot; [midFlight] is where it was if Voltar came during
     * the opening flight (it then goes straight back from there, 340 ms, owner 19/12 00:38).
     */
    fun closeFly(keys: List<FlyKey>, midFlight: Boolean, circleNow: Float) {
        captureFrom()
        val cur = tracks[selected].last()
        tracks[selected] = McTrack(if (cur < 0) -1 else cur).also { it.set(0f, -1, if (midFlight) 80f else 90f) }
        flyKeys = keys
        flyDur = if (midFlight) 340f else 600f
        circleFrom = circleNow; circleTo = 16f; circleDur = if (midFlight) 320f else 560f; circleEase = McEase.cb(0.5f, 0f, 0.6f, 1f)
        hideAt = circleDur; seatAt = flyDur
        flyMid = midFlight
        start(Kind.CloseFly)
    }
    private var flyMid = false

    /** Closing with nothing to fly (or animations reduced): the card goes in, the screen fades out. */
    fun closePlain() {
        captureFrom()
        if (!reduced) { val cur = tracks[selected].last(); tracks[selected] = McTrack(cur).also { if (cur > 0) it.run(0f, cur, 0, 45f) } }
        hideAt = if (reduced) 0f else 380f; seatAt = if (reduced) 0f else 400f
        start(Kind.ClosePlain)
    }

    private fun captureFrom() {
        riseFrom = FloatArray(3) { rise(it).first }
        guideFrom = guideAlpha(); ledFrom = ledAlpha(); stageAlphaFrom = stageAlpha()
    }

    fun settled(): Boolean = kind == Kind.Settled || kind == Kind.OpenStill || (now >= endAt())
    fun closing(): Boolean = kind == Kind.CloseFly || kind == Kind.ClosePlain

    /** When the current scene has nothing more to animate. */
    fun endAt(): Float = when (kind) {
        Kind.OpenFly -> 1300f
        Kind.OpenPlain -> 1100f
        Kind.Idle, Kind.OpenStill, Kind.Settled -> 0f
        Kind.Wiggle -> 320f
        Kind.Switch -> 1000f
        Kind.CloseFly -> maxOf(seatAt, hideAt) + 20f
        Kind.ClosePlain -> seatAt + 20f
    }

    private val t get() = now

    // ---- the circle that opens the screen from the Home slot (owner, 19/12 00:45) ----
    fun circleR(): Float? = when {
        kind == Kind.OpenFly && t < circleDur + 1f -> circleFrom + (circleTo - circleFrom) * seg(t, 0f, circleDur, circleEase)
        kind == Kind.CloseFly -> circleFrom + (circleTo - circleFrom) * seg(t, 0f, circleDur, circleEase)
        else -> null
    }

    /** Whole-screen fade, only for the opening and closing without the flight. */
    fun screenAlpha(): Float = when (kind) {
        Kind.Idle -> 0f
        Kind.OpenPlain -> seg(t, 70f, 260f, McEase.EaseOut)
        Kind.ClosePlain -> if (reduced) 0f else 1f - seg(t, 200f, 180f, McEase.cb(0.42f, 0f, 1f, 1f))
        Kind.CloseFly -> if (t >= hideAt) 0f else 1f
        else -> 1f
    }
    fun screenTy(): Float = if (kind == Kind.OpenPlain) 14f * (1f - seg(t, 70f, 260f, McEase.EaseOut)) else 0f

    // ---- the console stage ----
    fun stageAlpha(): Float = if (kind == Kind.OpenFly) seg(t, 140f, 460f, McEase.cb(0.2f, 0f, 0f, 1f)) else 1f
    fun stageTy(): Float {
        val enter = if (kind == Kind.OpenFly) -18f * (1f - seg(t, 140f, 460f, McEase.cb(0.2f, 0f, 0f, 1f))) else 0f
        val leave = if (kind == Kind.CloseFly && t < circleDur * 0.7f) -12f * seg(t, 0f, circleDur * 0.7f, McEase.cb(0.4f, 0f, 1f, 1f)) else 0f
        return enter + leave + shake()
    }
    /** The click when the card seats: the console gives 1 px and comes back (editor click(), 180 ms). */
    private fun shake(): Float {
        val at = when (kind) { Kind.OpenFly -> 700f; Kind.OpenPlain -> 500f; Kind.Switch -> 450f; else -> return 0f }
        if (reduced || t < at || t > at + 180f) return 0f
        val p = McEase.EaseOut.transform((t - at) / 180f)
        return when {
            p < 0.35f -> p / 0.35f
            p < 0.70f -> 1f + (-0.4f - 1f) * (p - 0.35f) / 0.35f
            else -> -0.4f + 0.4f * (p - 0.70f) / 0.30f
        }
    }

    // ---- what appears after the card seats: the LED, the panel, tabs and list, the guide line ----
    private fun onAt(): Float = when (kind) { Kind.OpenFly -> 720f; Kind.OpenPlain -> 520f; else -> 0f }

    /** (alpha, translateY) of the three rising blocks: panel, tabs, list. */
    fun rise(i: Int): Pair<Float, Float> = when (kind) {
        Kind.OpenFly, Kind.OpenPlain -> { val s = onAt() - 160f + i * 60f; Pair(seg(t, s, 280f, McEase.Ease), 12f * (1f - seg(t, s, 280f, McEase.cb(0.2f, 0.8f, 0.2f, 1f)))) }
        Kind.CloseFly, Kind.ClosePlain -> if (reduced) Pair(0f, 12f) else Pair(riseFrom[i] * (1f - seg(t, 0f, 280f, McEase.Ease)), 12f * seg(t, 0f, 280f, McEase.cb(0.2f, 0.8f, 0.2f, 1f)))
        Kind.Switch -> if (reduced) Pair(1f, 0f) else if (t < 200f) Pair(1f - seg(t, 0f, 180f, McEase.Ease), 12f * seg(t, 0f, 180f, McEase.cb(0.2f, 0.8f, 0.2f, 1f)))
            else { val s = 300f + i * 60f; Pair(seg(t, s, 280f, McEase.Ease), 12f * (1f - seg(t, s, 280f, McEase.cb(0.2f, 0.8f, 0.2f, 1f)))) }
        else -> Pair(1f, 0f)
    }

    /** The green LED beside the slot whose card is out. */
    fun ledAlpha(): Float = when (kind) {
        Kind.OpenFly, Kind.OpenPlain -> seg(t, onAt() + 80f, 200f, McEase.Ease)
        Kind.CloseFly, Kind.ClosePlain -> if (reduced) 0f else ledFrom * (1f - seg(t, 60f, 200f, McEase.Ease))
        Kind.Switch -> if (reduced) 1f else if (t < 450f) 1f - seg(t, 0f, 200f, McEase.Ease) else seg(t, 450f, 200f, McEase.Ease)
        else -> 1f
    }
    fun ledSlot(): Int = if (kind == Kind.Switch && !reduced && t < 450f) switchFrom else selected

    /** Guide line (owner, 18/12 08:38, "Linha com dobra"): its opacity, and how much of it is drawn. */
    fun guideAlpha(): Float = when (kind) {
        Kind.OpenFly, Kind.OpenPlain -> seg(t, onAt() + 140f, 200f, McEase.Ease)
        Kind.CloseFly, Kind.ClosePlain -> if (reduced) 0f else guideFrom * (1f - seg(t, 0f, 200f, McEase.Ease))
        Kind.Switch -> if (reduced) 1f else if (t < 470f) 1f - seg(t, 0f, 150f, McEase.Ease) else seg(t, 470f, 200f, McEase.Ease)
        else -> 1f
    }
    fun guideDraw(): Float = when (kind) {
        Kind.OpenFly, Kind.OpenPlain -> seg(t, onAt() + 140f, 420f, McEase.EaseOut)
        Kind.Switch -> if (reduced) 1f else if (t < 470f) 1f else seg(t, 470f, 420f, McEase.EaseOut)
        else -> 1f
    }
    fun guideSlot(): Int = if (kind == Kind.Switch && !reduced && t < 470f) switchFrom else selected

    // ---- the flying card ----
    fun flyPose(): FlyPose? = when (kind) {
        Kind.OpenFly -> if (t < 700f) keyframes(flyKeys, (t / flyDur).coerceIn(0f, 1f)) else null
        Kind.CloseFly -> if (t < seatAt) keyframes(flyKeys, (t / flyDur).coerceIn(0f, 1f)) else null
        else -> null
    }
    fun flyAlpha(): Float = when (kind) {
        Kind.OpenFly -> 1f - seg(t, 560f, 120f)
        Kind.CloseFly -> if (flyMid) 1f else seg(t, 0f, 90f)
        else -> 0f
    }
}
