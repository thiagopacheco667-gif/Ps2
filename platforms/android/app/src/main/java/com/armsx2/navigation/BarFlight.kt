package com.armsx2.navigation

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Nexus2: the bubble's flight between two tabs, line for line the approved editor's `frame2` (owner, 17/12, item 6: "voo
 * da bolha da barra num arco só, esticando no voo e achatando ao pousar"). One continuous arc (a quadratic curve from
 * the seat to just under the new seat, its top at [AP]), stretched a little along its path while fast and squashed on
 * landing; the notch closes as it lifts and opens as it comes down; a faint glow while it is a point of light.
 *
 * Positions are in px: [x0]/[x1] are the two tabs' centres, [u] the density (the editor's numbers are CSS px = dp).
 * [t] is the linear progress 0..1 over 620 + 60 × |tabs apart| ms.
 */
internal class BarFrame(
    /** The bubble's centre x and top y. */
    val bx: Float, val by: Float,
    /** The notch's centre and depth (0 = straight edge, 1 = open). */
    val nx: Float, val d: Float,
    /** The bubble's scale across and along [angle] (degrees), before the screen-width factor. */
    val sx: Float, val sy: Float, val angle: Float,
    /** The bubble icon's opacity, and whether it is still the old tab's icon. */
    val iconA: Float, val iconFrom: Boolean,
    /** Glow around the bubble (0..1). */
    val glow: Float,
    /** Opacity of the old and the new tab's icon in the bar. */
    val fromA: Float, val toA: Float,
)

internal object BarFlight {
    const val SEAT = 10f
    const val AP = -21f
    const val REST = 0.914f     // the editor's N?.914 (32/35 dp)
    const val FL = 0.686f       // the editor's N?.686 (24/35 dp)
    const val CY = (AP - 0.5f * SEAT - 0.75f) / 0.5f
    private const val TR = 0.8f

    private fun eio(t: Float) = if (t < 0.5f) 2f * t * t else 1f - (-2f * t + 2f).let { it * it } / 2f
    private fun eo(t: Float) = 1f - (1f - t).let { it * it * it }
    private fun cl(v: Float) = v.coerceIn(0f, 1f)

    /** The duration of a flight across [steps] tabs, as in the editor. */
    fun durationMs(steps: Int) = 620 + 60 * kotlin.math.abs(steps)

    fun rest(x: Float, u: Float) = BarFrame(x, SEAT * u, x, 1f, REST, REST, 0f, 1f, false, 0f, 1f, 0f)

    fun frame(t: Float, x0: Float, x1: Float, u: Float): BarFrame {
        if (t >= 1f) return rest(x1, u)
        val seat = SEAT * u; val cy = CY * u; val ap = AP * u
        val xm = (x0 + x1) / 2f
        return if (t < TR) {
            val uu = t / TR; val s = eio(uu); val m = 1f - s
            val bx = m * m * x0 + 2f * m * s * xm + s * s * x1
            val by = m * m * seat + 2f * m * s * cy + s * s * (seat + 3f * u)
            val dx = 2f * m * (xm - x0) + 2f * s * (x1 - xm)
            val dy = 2f * m * (cy - seat) + 2f * s * (seat + 3f * u - cy)
            val a = (atan2(dy, dx) * 180.0 / PI).toFloat()
            val sp = sin(PI.toFloat() * uu)
            val base = when {
                uu < 0.22f -> REST - (REST - FL) * eo(uu / 0.22f)
                uu > 0.74f -> FL + (0.96f - FL) * eo((uu - 0.74f) / 0.26f)
                else -> FL
            }
            val st = 1f + 0.14f * sp
            val lift = cl((seat - by) / (seat - ap))
            var fa = 1f; var ta = 1f
            val nx: Float; val d: Float
            if (s < 0.5f) { nx = x0; d = 1f - eo(cl(lift * 1.8f)); fa = cl(lift * 1.6f) }
            else { nx = x1; d = eo(cl(1f - lift * 1.8f)); ta = 1f - eo(cl((s - 0.55f) / 0.35f)) }
            BarFrame(bx, by, nx, d, base * st, base / sqrt(st), a, 1f - cl(uu / 0.14f), true, sp, fa, ta)
        } else {
            val v = (t - TR) / (1f - TR)
            val k = maxOf(0f, 1f - v / 0.6f)
            val base = if (v < 0.4f) 0.96f + 0.04f * eo(v / 0.4f) else 1f - (1f - REST) * eio((v - 0.4f) / 0.6f)
            BarFrame(x1, seat + 3f * u * (1f - eo(v)), x1, 1f, base * (1f + 0.12f * k), base * (1f - 0.12f * k), 0f,
                eo(cl((v - 0.1f) / 0.5f)), false, 0.4f * (1f - v), 1f, 0f)
        }
    }
}
