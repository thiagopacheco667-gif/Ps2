package com.armsx2.ui.home

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.armsx2.GameInfo
import com.armsx2.R
import com.armsx2.runtime.MainActivityRuntime
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The Home's CD tray with its smoked glass lid (owner, editor 18/12, items 10, 11 and 14; editor "9 melhorias", 19/12).
 *
 * The tray, the hinge and the lid are the editor's own drawings (estrutura5.py), rasterised from the editor's SVG layers
 * at 3 px per editor unit (tools/nexus_home_cd_lid/build.py), so the app draws exactly what was approved:
 *   home_cd_under  — the cavity (chamfered rim, wall, floor), under the disc;
 *   home_cd_over   — the disc's edge, the deep hole and the spindle, over the disc;
 *   home_cd_hinge  — the hinge moulded in the panel;
 *   home_cd_f00..25 — the lid, one picture every 2° from closed (0°) to 50° open.
 * Every picture covers the same box: x −4…104, y −10…108 in units of the 99-unit tray.
 *
 * The lid starts ajar (50°) while the shelf is browsed, closes when Jogar/Continuar is pressed — the game opens only
 * once it has finished closing (about half a second, owner 18/12) — and opens again when another game comes to the
 * middle. A tap on the lid, the hinge or the disc closes it; another tap opens it. Same spring as the editor. With the
 * phone's reduced animations, the lid goes straight to its place (owner, 19/12, item 8).
 */

/** Where the pictures sit, in tray units (the tray is 99 units wide). */
private const val LID_X = -4f
private const val LID_Y = -10f
private const val LID_W = 108f
private const val LID_H = 118f
private const val LID_OPEN = 50f

private val LidFrames = intArrayOf(
    R.drawable.home_cd_f00, R.drawable.home_cd_f01, R.drawable.home_cd_f02, R.drawable.home_cd_f03, R.drawable.home_cd_f04,
    R.drawable.home_cd_f05, R.drawable.home_cd_f06, R.drawable.home_cd_f07, R.drawable.home_cd_f08, R.drawable.home_cd_f09,
    R.drawable.home_cd_f10, R.drawable.home_cd_f11, R.drawable.home_cd_f12, R.drawable.home_cd_f13, R.drawable.home_cd_f14,
    R.drawable.home_cd_f15, R.drawable.home_cd_f16, R.drawable.home_cd_f17, R.drawable.home_cd_f18, R.drawable.home_cd_f19,
    R.drawable.home_cd_f20, R.drawable.home_cd_f21, R.drawable.home_cd_f22, R.drawable.home_cd_f23, R.drawable.home_cd_f24,
    R.drawable.home_cd_f25,
)

/** The lid pictures, decoded the first time they are shown (about 0.45 MB each) and dropped while a game runs, so the
 *  emulation never carries them. */
private object LidFrameCache {
    private val cache = android.util.LruCache<Int, ImageBitmap>(LidFrames.size)
    fun get(res: android.content.res.Resources, i: Int): ImageBitmap =
        cache.get(i) ?: BitmapFactory.decodeResource(res, LidFrames[i], BitmapFactory.Options().apply { inScaled = false })
            .asImageBitmap().also { cache.put(i, it) }
    fun clear() = cache.evictAll()
}

/** The lid's angle (0 closed … 52) and speed, and whether it should be open. */
@Stable
internal class CdLid {
    var angle by mutableFloatStateOf(LID_OPEN)
    var speed by mutableFloatStateOf(0f)
    var open by mutableStateOf(true)
    val frame: Int get() = (angle / 2f).roundToInt().coerceIn(0, LidFrames.size - 1)

    /** Closes the lid and returns once it has settled (or after a short safety limit). */
    suspend fun closeAndWait() {
        open = false
        withTimeoutOrNull(900) { snapshotFlow { angle <= 0.05f && abs(speed) < 0.5f }.first { it } }
    }
}

/** The phone's "remove animations" setting (Accessibility / Developer options): animator scale 0. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching {
            android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/** Runs the editor's spring (lidStep): open 150 / 24, close 140 / 21, a small bounce on the stop. Only while it moves. */
@Composable
internal fun CdLidMotion(lid: CdLid, reduced: Boolean) {
    LaunchedEffect(lid, reduced) {
        var first = true
        snapshotFlow { lid.open }.collectLatest { open ->
            // Tampa do CD (approved 18/12): opening, or on its way down; not for the lid as the screen comes up.
            if (!first) com.armsx2.NexusSons.tampa(open)
            first = false
            val tg = if (open) LID_OPEN else 0f
            if (reduced) { lid.angle = tg; lid.speed = 0f; return@collectLatest }
            var last = 0L
            while (true) {
                val settled = withFrameNanos { n ->
                    val dt = if (last == 0L) 0.016f else ((n - last) / 1e9f).coerceAtMost(0.05f)
                    last = n
                    var t = lid.angle; var v = lid.speed
                    v += if (tg > t) (150f * (tg - t) - 24f * v) * dt else (140f * (tg - t) - 21f * v) * dt
                    t += v * dt
                    if (t < 0f) { t = 0f; v = if (abs(v) > 8f) -v * 0.22f else 0f }
                    if (t > 52f) { t = 52f; v = 0f }
                    com.armsx2.NexusSons.lidFrame(lid.angle, lid.speed, t)
                    lid.angle = t; lid.speed = v
                    abs(t - tg) < 0.05f && abs(v) < 0.5f
                }
                if (settled) { lid.angle = tg; lid.speed = 0f; break }
            }
        }
    }
    // Nothing of the lid stays in memory while a game runs.
    LaunchedEffect(Unit) {
        snapshotFlow { MainActivityRuntime.eState.value == com.armsx2.EmuState.RUNNING }.collectLatest { if (it) { LidFrameCache.clear(); com.armsx2.ui.nexus.cena.CenaArte.solta() } }
    }
}

/** The tray with the disc and the lid. [disc] is drawn between the cavity and the disc's edge. */
@Composable
internal fun LidTray(game: GameInfo?, size: Dp, lid: CdLid, angle: () -> Float, modifier: Modifier = Modifier) {
    val res = LocalContext.current.resources
    val under = ImageBitmap.imageResource(R.drawable.home_cd_under)
    val over = ImageBitmap.imageResource(R.drawable.home_cd_over)
    val hinge = ImageBitmap.imageResource(R.drawable.home_cd_hinge)
    val u = size / 99f
    val box = Modifier.requiredSize(u * LID_W, u * LID_H)
    // The pictures' box centred like the tray's: offset from the tray's centre.
    val dx = u * (LID_X + LID_W / 2f - 49.5f)
    val dy = u * (LID_Y + LID_H / 2f - 49.5f)
    Box(
        modifier.size(size)
            .homeFocusRing(size / 2)
            // A on the pad arrives as DPAD_CENTER (MainActivityRuntime's router); the key handler sits outside the focus target.
            .onKeyEvent { e ->
                if (e.type == KeyEventType.KeyUp && (e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter)) {
                    lid.open = !lid.open; true
                } else false
            }
            .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(box.offset(dx, dy)) { drawLayer(under) }
        if (game != null) com.armsx2.ui.nexus.NexusDisc(game, size - 6.dp, angle, trayStyle = true)
        Canvas(
            box.offset(dx, dy).pointerInput(lid) {
                // Only the drawn parts answer (owner, 18/12): the lid, the hinge and the disc.
                detectTapGestures { p ->
                    val ux = p.x / this.size.width * LID_W + LID_X
                    val uy = p.y / this.size.height * LID_H + LID_Y
                    val onDisc = (ux - 49.5f) * (ux - 49.5f) + (uy - 49.5f) * (uy - 49.5f) <= 46.5f * 46.5f
                    if (onDisc || opaque(hinge, p, this.size) || opaque(LidFrameCache.get(res, lid.frame), p, this.size)) {
                        lid.open = !lid.open
                    }
                }
            },
        ) {
            if (game != null) drawLayer(over)
            drawLayer(hinge)
            drawLayer(LidFrameCache.get(res, lid.frame))
        }
    }
}

/**
 * The Library's lid (owner, 18/12, items 13 and 14): the same hinge and glass lid as the Home's, over the panel's own well
 * and disc, scaled to the well (the editor draws the 99-unit tray at 2.128 % inside the 88 px well: 0.851). [size] is the
 * well's size. A tap on the lid, the hinge or the disc closes it; another tap opens it. Nothing else answers.
 */
@Composable
internal fun LidOverlay(size: Dp, lid: CdLid, modifier: Modifier = Modifier) {
    val res = LocalContext.current.resources
    val hinge = ImageBitmap.imageResource(R.drawable.home_cd_hinge)
    val tray = size * (1f - 2f * 0.02128f)
    val u = tray / 99f
    val dx = u * (LID_X + LID_W / 2f - 49.5f)
    val dy = u * (LID_Y + LID_H / 2f - 49.5f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.requiredSize(u * LID_W, u * LID_H).offset(dx, dy).pointerInput(lid) {
                detectTapGestures { p ->
                    val ux = p.x / this.size.width * LID_W + LID_X
                    val uy = p.y / this.size.height * LID_H + LID_Y
                    val onDisc = (ux - 49.5f) * (ux - 49.5f) + (uy - 49.5f) * (uy - 49.5f) <= 47f * 47f
                    if (onDisc || opaque(hinge, p, this.size) || opaque(LidFrameCache.get(res, lid.frame), p, this.size)) {
                        lid.open = !lid.open
                    }
                }
            },
        ) {
            drawLayer(hinge)
            drawLayer(LidFrameCache.get(res, lid.frame))
        }
    }
}

private fun DrawScope.drawLayer(img: ImageBitmap) {
    drawImage(img, srcOffset = IntOffset.Zero, srcSize = IntSize(img.width, img.height), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
}

private fun opaque(img: ImageBitmap, p: Offset, box: IntSize): Boolean {
    val x = (p.x / box.width * img.width).toInt().coerceIn(0, img.width - 1)
    val y = (p.y / box.height * img.height).toInt().coerceIn(0, img.height - 1)
    val px = IntArray(1)
    img.readPixels(px, startX = x, startY = y, width = 1, height = 1)
    return (px[0] ushr 24) > 24
}

/**
 * The one visible focus of the Home for the controller and the keyboard (owner, 19/12, item 3): a 2 dp #8CC0FF outline
 * 3 dp away from the element, only while the pad drives the interface (as the app's other focus rings).
 */
internal fun Modifier.homeFocusRing(radius: Dp): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this.onFocusChanged { focused = it.isFocused || it.hasFocus }
        .drawWithContent {
            drawContent()
            if (focused && com.armsx2.ui.common.PadInput.active.value) {
                val gap = 3.dp.toPx(); val w = 2.dp.toPx(); val o = gap + w / 2f
                drawRoundRect(
                    Color(0xFF8CC0FF), Offset(-o, -o), Size(size.width + 2f * o, size.height + 2f * o),
                    CornerRadius(radius.toPx() + o), style = Stroke(w),
                )
            }
        }
}
