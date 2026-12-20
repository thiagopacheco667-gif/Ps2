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
 * logo's exact place and shrinks into it — the header shows the same 3D N on a black tile —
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
    internal fun finish() {
        val was = active.value
        holdHome.value = false; coverHeader.value = false; active.value = false
        if (was) { com.armsx2.LibraryMusic.afterBoot(); com.armsx2.NexusAmbient.afterBoot() }
    }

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

/** Inner padding of the header logo tile, shared so the flight lands exactly on it. */
val BootLogoPad = 3.dp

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
    val plate = ImageBitmap.imageResource(clip.plate)
    val nImg = ImageBitmap.imageResource(clip.n)
    val landImg = ImageBitmap.imageResource(Land.n)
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
            val crop0 = map(clip.crop)
            // Where the N ends: the header tile, where the same N image sits fitted inside its padding.
            val pad = BootLogoPad.toPx()
            val inner = target?.let { Rect(it.left + pad, it.top + pad, it.right - pad, it.bottom - pad) }
            val fly = if (target != null) seg(now, 250f, 1350f) else 0f
            val gone = if (target == null) seg(now, 300f, 900f) else 0f
            val outAfter = 1f - seg(now, HANDOFF, HANDOFF + 250f)
            // The header's black tile fading in under the N as it lands.
            if (target != null) {
                val tileA = seg(now, 1050f, 1350f) * outAfter
                if (tileA > 0f) drawRoundRect(Color.Black, target.topLeft, target.size, CornerRadius(10.dp.toPx()), alpha = tileA)
            }
            // The N travels from its place in the clip to the same image fitted in the header tile
            // (the header always shows the landscape crop; the portrait one is the same N and swaps
            // in at landing). Screen-blended, so the image's black adds nothing.
            val nA = (1f - gone) * outAfter
            if (nA > 0f) {
                val img = if (inner != null && clip !== Land && fly >= 1f) landImg else nImg
                val cw = if (img === landImg) Land.crop.width else clip.crop.width
                val ch = if (img === landImg) Land.crop.height else clip.crop.height
                var r = crop0
                if (inner != null) {
                    val sF = minOf(inner.width / cw, inner.height / ch)
                    val end = Rect(Offset(inner.center.x - cw * sF / 2f, inner.center.y - ch * sF / 2f), Size(cw * sF, ch * sF))
                    r = Rect(
                        crop0.left + (end.left - crop0.left) * fly, crop0.top + (end.top - crop0.top) * fly,
                        crop0.right + (end.right - crop0.right) * fly, crop0.bottom + (end.bottom - crop0.bottom) * fly,
                    )
                }
                drawImage(
                    img, dstOffset = IntOffset(r.left.toInt(), r.top.toInt()),
                    dstSize = IntSize(r.width.toInt().coerceAtLeast(1), r.height.toInt().coerceAtLeast(1)),
                    alpha = nA, blendMode = BlendMode.Screen,
                )
            }
            // The header's NEXUS2 beside the icon, then the real one takes over.
            if (target != null && nameRect != null) {
                val a = seg(now, 1300f, 1600f) * outAfter
                if (a > 0f) drawText(smallName, topLeft = Offset(nameRect.left - 8.dp.toPx() * (1f - a), nameRect.top), alpha = a)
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
                            // The clip's own sound, at the interface sounds' level (never over the
                            // app), and only when the startup sound is on.
                            val introSound = ctx.getSharedPreferences("ARMSX2", android.content.Context.MODE_PRIVATE).getBoolean("ui.bootIntro.sound", true)
                            val v = if (introSound && com.armsx2.MenuSfx.enabled.value && com.armsx2.MenuSfx.bootEnabled.value)
                                com.armsx2.MenuSfx.volumePercent.value.coerceIn(0, 100) / 100f else 0f
                            mp.setVolume(v, v)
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
