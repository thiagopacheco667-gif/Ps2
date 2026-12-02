package com.armsx2.ui.nexus

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.lerp as lerpOffset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.armsx2.R
import kotlinx.coroutines.flow.first

/**
 * Nexus2 boot. A pre-rendered 3D clip (res/raw/boot3d_*.mp4: blue horizon flare, the N rising as
 * blue glass and turning to metal, NEXUS2, floor reflection) plays first. On its last frame the
 * picture is swapped for the same frame in two layers — the scene without the N
 * (boot3d_plate_*) and the N alone (boot3d_n_*), drawn with Screen so its black is see-through —
 * which look identical, so there is no cut. Then the scene fades, the N flies to the Home header
 * logo's exact place, shrinks, the hexagon traces itself around it and it becomes the flat icon;
 * NEXUS2 appears beside it and the dark falls away over the Home.
 *
 * Once per launch ([com.armsx2.BootSplashActivity] decides). Landscape and portrait have their own
 * clip, centre-cropped like the video. Tap skips. If the header is not on screen (setup, a game
 * opened directly) the N fades in place. The flight is one Canvas read in the draw phase.
 */
object NexusBoot {
    /** Overlay showing. Set before Main composes so the Home never flashes first. */
    val active = mutableStateOf(false)
    /** Home holds its own entrance until the logo has nearly arrived. */
    val holdHome = mutableStateOf(false)
    /** Header logo/name hidden while the travelling copy is the one on screen. */
    val coverHeader = mutableStateOf(false)
    internal val logoTarget = mutableStateOf<Rect?>(null)
    internal val nameTarget = mutableStateOf<Rect?>(null)

    fun start() { holdHome.value = true; coverHeader.value = true; active.value = true }
    internal fun finish() { holdHome.value = false; coverHeader.value = false; active.value = false }

    /** Waits (in an entrance effect) until the Home may animate in. */
    suspend fun awaitHome() { snapshotFlow { holdHome.value }.first { !it } }
}

/** The header logo: reports where it sits and stays hidden while the travelling logo is drawn. */
fun Modifier.bootLogoTarget(): Modifier = this
    .onGloballyPositioned { NexusBoot.logoTarget.value = it.boundsInWindow() }
    .graphicsLayer { alpha = if (NexusBoot.coverHeader.value) 0f else 1f }

fun Modifier.bootNameTarget(): Modifier = this
    .onGloballyPositioned { NexusBoot.nameTarget.value = it.boundsInWindow() }
    .graphicsLayer { alpha = if (NexusBoot.coverHeader.value) 0f else 1f }

/** Clears a target when the header leaves the screen, so a stale place is never flown to. */
@Composable
fun BootTargetsLifecycle() {
    DisposableEffect(Unit) { onDispose { NexusBoot.logoTarget.value = null; NexusBoot.nameTarget.value = null } }
}

/** One clip's frame size, where its N crop sits, and the N itself inside that frame (pixels). */
private class Clip(val video: Int, val plate: Int, val n: Int, val fw: Float, val fh: Float, val crop: Rect, val nBox: Rect)

private val Land = Clip(R.raw.boot3d_land, R.drawable.boot3d_plate_land, R.drawable.boot3d_n_land, 1600f, 720f,
    Rect(551f, 121f, 1064f, 485f), Rect(587.3f, 157.7f, 1028.3f, 449.9f))
private val Port = Clip(R.raw.boot3d_port, R.drawable.boot3d_plate_port, R.drawable.boot3d_n_port, 720f, 1600f,
    Rect(146f, 594f, 587f, 910f), Rect(183f, 630.5f, 551.3f, 874.2f))

// Flight timeline, in ms after the clip's last frame.
private const val TOTAL = 2000f
private const val RELEASE = 1200f // Home entrance and the dark fading away
private const val HANDOFF = 1700f // the real header takes over

private fun seg(t: Float, a: Float, b: Float, eased: Boolean = true): Float {
    val x = ((t - a) / (b - a)).coerceIn(0f, 1f)
    return if (eased) FastOutSlowInEasing.transform(x) else x
}

@Composable
fun NexusBootOverlay() {
    if (!NexusBoot.active.value) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val clip = if (constraints.maxHeight > constraints.maxWidth) Port else Land
        BootScene(clip)
    }
}

@Composable
private fun BootScene(clip: Clip) {
    var videoDone by remember(clip) { mutableStateOf(false) }
    val t = remember { Animatable(0f) }
    // A clip that never starts (codec, storage) must not hold the app: go straight to the flight.
    LaunchedEffect(clip) { kotlinx.coroutines.delay(10_000); videoDone = true }
    LaunchedEffect(videoDone) {
        if (!videoDone) return@LaunchedEffect
        t.animateTo(TOTAL, tween(TOTAL.toInt(), easing = LinearEasing))
        NexusBoot.finish()
    }
    LaunchedEffect(videoDone) {
        if (!videoDone) return@LaunchedEffect
        snapshotFlow { t.value }.first { it >= RELEASE }
        NexusBoot.holdHome.value = false
        snapshotFlow { t.value }.first { it >= HANDOFF }
        NexusBoot.coverHeader.value = false
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val logo = painterResource(R.drawable.nexus_logo)
    val plate = ImageBitmap.imageResource(clip.plate)
    val nImg = ImageBitmap.imageResource(clip.n)
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    // Same text and style as the header's, so the hand-off is invisible.
    val smallName = remember(base) {
        measurer.measure(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Color(0xFFE8ECF7))) { append("NEXUS") }
                withStyle(SpanStyle(color = Color(0xFF7FB3FF), fontWeight = FontWeight.Medium)) { append("2") }
            },
            base.copy(fontSize = 18.sp, fontWeight = FontWeight.Light, letterSpacing = 6.sp),
            maxLines = 1,
        )
    }
    val hexPath = remember {
        Path().apply { moveTo(54f, 25f); lineTo(79f, 39.5f); lineTo(79f, 68.5f); lineTo(54f, 83f); lineTo(29f, 68.5f); lineTo(29f, 39.5f); close() }
    }
    val hexLen = remember { PathMeasure().apply { setPath(hexPath, false) }.length }

    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .pointerInput(Unit) { detectTapGestures { NexusBoot.finish() } },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val now = if (videoDone) t.value else -1f
            val dark = 1f - seg(now, RELEASE, RELEASE + 600f)
            drawRect(Color(0xFF000000), alpha = dark)
            if (!videoDone) return@Canvas
            // Centre-crop, the same mapping the video uses.
            val sc = maxOf(size.width / clip.fw, size.height / clip.fh)
            val ox = (size.width - clip.fw * sc) / 2f
            val oy = (size.height - clip.fh * sc) / 2f
            fun map(r: Rect) = Rect(ox + r.left * sc, oy + r.top * sc, ox + r.right * sc, oy + r.bottom * sc)

            val plateA = 1f - seg(now, 0f, 450f)
            if (plateA > 0f) drawImage(
                plate, dstOffset = IntOffset(ox.toInt(), oy.toInt()),
                dstSize = IntSize((clip.fw * sc).toInt(), (clip.fh * sc).toInt()), alpha = plateA,
            )

            val target = NexusBoot.logoTarget.value?.translate(-origin.x, -origin.y)
            val nameRect = NexusBoot.nameTarget.value?.translate(-origin.x, -origin.y)
            val n0 = map(clip.nBox)
            // Where the N ends: the flat icon's N strokes (viewport 40..68 × 39..69 of 108).
            val fly = if (target != null) seg(now, 250f, 1350f) else 0f
            val k1 = if (target != null) (target.height * 30f / 108f) / n0.height else 1f
            val k = 1f + (k1 - 1f) * fly
            val c1 = target?.let { Offset(it.left + it.width * 54f / 108f, it.top + it.height * 54f / 108f) } ?: n0.center
            val c = lerpOffset(n0.center, c1, fly)
            val gone = if (target == null) seg(now, 300f, 900f) else 0f
            val flatIn = if (target != null) seg(now, 1050f, 1350f) else 0f
            val outAfter = 1f - seg(now, HANDOFF, HANDOFF + 250f)

            // The N (its own crop, scaled about its centre), Screen-blended: black adds nothing.
            val nA = (1f - gone) * (1f - flatIn)
            if (nA > 0f) {
                val crop = map(clip.crop)
                val left = c.x + (crop.left - n0.center.x) * k
                val top = c.y + (crop.top - n0.center.y) * k
                drawImage(
                    nImg, dstOffset = IntOffset(left.toInt(), top.toInt()),
                    dstSize = IntSize((crop.width * k).toInt().coerceAtLeast(1), (crop.height * k).toInt().coerceAtLeast(1)),
                    alpha = nA, blendMode = BlendMode.Screen,
                )
            }

            if (target != null) {
                // Icon box that grows from the N's current size: 108 units around its centre.
                val unit = n0.height * k / 30f
                val hex = seg(now, 550f, 1250f)
                if (hex > 0f && flatIn < 1f) {
                    val part = Path()
                    PathMeasure().apply { setPath(hexPath, false); getSegment(0f, hexLen * hex, part, true) }
                    withTransform({ translate(c.x - 54f * unit, c.y - 54f * unit); scale(unit, unit, Offset.Zero) }) {
                        drawPath(part, Color(0xFF6FA8FF), alpha = 1f - flatIn, style = Stroke(4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                // The real header icon (same drawable, same rounded clip) taking over at the end.
                if (flatIn > 0f) {
                    val a = flatIn * outAfter
                    val sz = target.width
                    val tl = target.topLeft
                    val clipPath = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(target, CornerRadius(10.dp.toPx()))) }
                    clipPath(clipPath) { translate(tl.x, tl.y) { with(logo) { draw(Size(sz, sz), alpha = a) } } }
                }
                // The header's NEXUS2 beside the icon, then the real one takes over.
                if (nameRect != null) {
                    val a = seg(now, 1300f, 1600f) * outAfter
                    if (a > 0f) drawText(smallName, topLeft = Offset(nameRect.left - 8.dp.toPx() * (1f - a), nameRect.top), alpha = a)
                }
            }
        }
        if (!videoDone) BootVideo(clip) { videoDone = true }
    }
}

/** The clip on a TextureView (composites with Compose, unlike a SurfaceView), centre-cropped. */
@Composable
private fun BootVideo(clip: Clip, onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    val player = remember { arrayOfNulls<android.media.MediaPlayer>(1) }
    DisposableEffect(clip) { onDispose { runCatching { player[0]?.release() }; player[0] = null } }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        val mp = android.media.MediaPlayer()
                        player[0] = mp
                        runCatching {
                            mp.setDataSource(ctx, Uri.parse("android.resource://${ctx.packageName}/${clip.video}"))
                            mp.setSurface(Surface(st))
                            mp.setVolume(0f, 0f)
                            mp.setOnPreparedListener {
                                val s = maxOf(w / clip.fw, h / clip.fh)
                                setTransform(Matrix().apply { setScale(clip.fw * s / w, clip.fh * s / h, w / 2f, h / 2f) })
                                it.start()
                            }
                            mp.setOnCompletionListener { done() }
                            mp.setOnErrorListener { _, _, _ -> done(); true }
                            mp.prepareAsync()
                        }.onFailure { done() }
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { runCatching { player[0]?.release() }; player[0] = null; return true }
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                }
            }
        },
    )
}
