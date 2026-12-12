package com.armsx2.ui.nexus

import android.content.Context
import android.opengl.Matrix
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Where one 3D memory card sits in its view, in pixels of that view (origin at the top left):
 * its centre, its height, how far it is turned (yaw, radians, negative shows its right side), how
 * far it leans back (pitch) and how high it is lifted.
 */
data class CardPose(val cx: Float, val cy: Float, val height: Float, val yaw: Float, val pitch: Float, val lift: Float = 0f)

/**
 * The PS2 memory card as a real 3D model (owner's choice "GLB", 12/12): the glTF built by
 * tools/nexus_memcard_glb.py, drawn by Filament into a transparent TextureView. It renders only
 * when a pose changes (no frame loop while still), and everything is released with the view. If
 * Filament cannot start on a device, [fallback] (the Compose drawing) is shown instead.
 */
@Composable
fun MemoryCards3D(poses: List<CardPose>, modifier: Modifier = Modifier, fallback: @Composable () -> Unit) {
    if (!Card3D.available) { fallback(); return }
    AndroidView(
        factory = { ctx -> CardsRenderer(ctx, poses.size).textureView },
        update = { v -> (v.tag as? CardsRenderer)?.setPoses(poses) },
        onRelease = { v -> (v.tag as? CardsRenderer)?.destroy() },
        modifier = modifier,
    )
}

/** True when the 3D cards can be drawn on this device (Filament loaded). */
val MemoryCard3DAvailable: Boolean get() = Card3D.available

private object Card3D {
    /** Filament and gltfio loaded (once); false on a device where they cannot. */
    val available: Boolean by lazy { runCatching { Filament.init(); Gltfio.init(); true }.getOrDefault(false) }

    private var glb: ByteArray? = null

    private var front: ByteArray? = null

    fun model(context: Context): ByteBuffer {
        val bytes = glb ?: context.assets.open("models/ps2_memory_card.glb").use { it.readBytes() }.also { glb = it }
        return ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).also { it.flip() }
    }

    fun frontModel(context: Context): ByteBuffer {
        val bytes = front ?: context.assets.open("models/ps2_front.glb").use { it.readBytes() }.also { front = it }
        return ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).also { it.flip() }
    }
}

private class CardsRenderer(context: Context, count: Int) : UiHelper.RendererCallback, Choreographer.FrameCallback {
    val textureView = TextureView(context).also { it.tag = this }
    private val engine = Engine.create()
    private val renderer = engine.createRenderer()
    private val scene = engine.createScene()
    private val view = engine.createView()
    private val camera = engine.createCamera(EntityManager.get().create())
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private val materials = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materials, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)
    private val sun = EntityManager.get().create()
    private val indirect: IndirectLight
    private val assets: List<FilamentAsset>
    private var swapChain: SwapChain? = null
    private var poses: List<CardPose> = emptyList()
    private var width = 0
    private var height = 0
    private var scheduled = false
    private var destroyed = false

    init {
        view.setScene(scene)
        view.setCamera(camera)
        view.setBlendMode(View.BlendMode.TRANSLUCENT)
        view.setAntiAliasing(View.AntiAliasing.FXAA)
        renderer.setClearOptions(Renderer.ClearOptions().apply { clear = true }) // clears to transparent
        camera.setExposure(16f, 1f / 125f, 100f)
        // A soft key light from the upper left, in front, and a cool even fill: plastic reads as
        // plastic, the gold contacts as metal.
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1f, 0.98f, 0.95f).intensity(105_000f).direction(0.45f, -0.6f, -0.7f).castShadows(false)
            .build(engine, sun)
        scene.addEntity(sun)
        indirect = IndirectLight.Builder().irradiance(1, floatArrayOf(0.78f, 0.84f, 1f)).intensity(26_000f).build(engine)
        scene.setIndirectLight(indirect)
        assets = (0 until count).mapNotNull {
            assetLoader.createAsset(Card3D.model(context))?.also { a ->
                resourceLoader.loadResources(a)
                a.releaseSourceData()
                scene.addEntities(a.entities)
            }
        }
        uiHelper.setOpaque(false)
        uiHelper.setRenderCallback(this)
        uiHelper.attachTo(textureView)
    }

    fun setPoses(next: List<CardPose>) {
        if (next == poses) return
        poses = next
        request()
    }

    private fun request() {
        if (scheduled || destroyed) return
        scheduled = true
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onNativeWindowChanged(surface: Surface) {
        swapChain?.let { engine.destroySwapChain(it) }
        swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
        request()
    }

    override fun onDetachedFromSurface() {
        swapChain?.let { engine.destroySwapChain(it); engine.flushAndWait() }
        swapChain = null
    }

    override fun onResized(width: Int, height: Int) {
        this.width = width
        this.height = height
        view.viewport = Viewport(0, 0, width, height)
        // Orthographic, in the view's own pixels (origin at the bottom left, y up).
        camera.setProjection(Camera.Projection.ORTHO, 0.0, width.toDouble(), 0.0, height.toDouble(), -2000.0, 2000.0)
        request()
    }

    private val m = FloatArray(16)
    private val tmp = FloatArray(16)

    override fun doFrame(frameTimeNanos: Long) {
        scheduled = false
        if (destroyed) return
        val sc = swapChain ?: return
        if (!uiHelper.isReadyToRender || width == 0) return
        val tm = engine.transformManager
        assets.forEachIndexed { i, a ->
            val p = poses.getOrNull(i) ?: return@forEachIndexed
            val s = p.height / MODEL_HEIGHT
            Matrix.setIdentityM(m, 0)
            // World y grows upwards (no mirroring anywhere: a mirrored model gets its faces culled
            // the wrong way and showed its inside, all black), so the pose's screen y is flipped here.
            Matrix.translateM(m, 0, p.cx, height - p.cy + p.lift, 0f)
            Matrix.scaleM(m, 0, s, s, s)
            Matrix.rotateM(tmp.also { Matrix.setIdentityM(it, 0) }, 0, Math.toDegrees(p.pitch.toDouble()).toFloat(), 1f, 0f, 0f)
            Matrix.multiplyMM(m, 0, m.copyOf(), 0, tmp, 0)
            Matrix.setIdentityM(tmp, 0)
            Matrix.rotateM(tmp, 0, Math.toDegrees(p.yaw.toDouble()).toFloat(), 0f, 1f, 0f)
            Matrix.multiplyMM(m, 0, m.copyOf(), 0, tmp, 0)
            // Connector end up, as the real card stands with its print the right way up.
            Matrix.setIdentityM(tmp, 0)
            Matrix.rotateM(tmp, 0, 180f, 0f, 0f, 1f)
            Matrix.multiplyMM(m, 0, m.copyOf(), 0, tmp, 0)
            tm.setTransform(tm.getInstance(a.root), m)
        }
        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        } else request()
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        Choreographer.getInstance().removeFrameCallback(this)
        uiHelper.detach()
        assets.forEach { scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        resourceLoader.destroy()
        assetLoader.destroy()
        materials.destroyMaterials()
        materials.destroy()
        engine.destroyEntity(sun)
        engine.destroyIndirectLight(indirect)
        swapChain?.let { engine.destroySwapChain(it) }
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(camera.entity)
        EntityManager.get().destroy(camera.entity)
        engine.destroy()
    }

    private companion object {
        const val MODEL_HEIGHT = 0.058f // metres, as tools/nexus_memcard_glb.py builds it
    }
}


/**
 * The library's PS2 front as a real 3D model (owner's choice, 12/12, editor RFjG9qXA6kFrV3sRKjhwP3:
 * strip 96 dp, camera almost front-on, cards half out, soft light): tools/nexus_ps2front_glb.py's
 * console front with the two memory cards lying in their openings, as on a real PS2. [pull] (0..1)
 * slides a card out while it is held and lights its LED; [present] hides a card whose slot is empty.
 */
data class FrontState(
    val present: List<Boolean>,
    val pull: List<Float>,
    /** 0..1 per card: how far it has come out of its slot towards the viewer (picked, owner 12/12). */
    val out: List<Float> = listOf(0f, 0f),
    /** The full-screen "inside the PS2" view (true) or the strip framing (false). */
    val stage: Boolean = false,
    /** 0..1: the camera flying in from afar to the slots (stage only). */
    val fly: Float = 1f,
)

/** The camera the front is seen with, shared by the renderer and the touch/LED overlay. */
object FrontCamera {
    const val FOV = 24f
    private const val ELEVATION = 0.22f // radians: "mais de frente", a sliver of the lit top edge shows
    val slotX = floatArrayOf(0.004f, 0.058f)
    const val SLOT_Y = -0.006f // the openings sit in the lower tier (front v2)
    const val CARD_OUT = 0.012f // how far a card shows out of its slot ("só a ponta", owner 12/12)

    /** Eye and centre for a view of [aspect] (width / height): the front fills it edge to edge. */
    fun eye(aspect: Float): FloatArray {
        // The whole console front in view, never cut (owner, 12/12): about 200 mm of width (it is
        // 170) and at least 68 mm of height (it is 51), so it sits on the page with room round it.
        val tv = kotlin.math.tan(Math.toRadians(FOV / 2.0))
        val dist = maxOf(0.1 / (tv * aspect), 0.034 / tv).toFloat()
        return floatArrayOf(0f, centre[1] + kotlin.math.sin(ELEVATION) * dist, kotlin.math.cos(ELEVATION) * dist)
    }

    val centre = floatArrayOf(0f, -0.002f, 0f)

    /**
     * Eye and centre of the camera. The strip frames the whole front; the stage ("inside the PS2",
     * owner's flow 12/12) ends close on the two openings and starts far off, [fly] going 0 -> 1.
     */
    fun pose(aspect: Float, stage: Boolean, fly: Float): Pair<FloatArray, FloatArray> {
        if (!stage) return eye(aspect) to centre
        // Stage (design review, 12/12): the whole console centred, about 185 mm across the screen,
        // sitting a little above the middle (~40% of the height), never cut at the sides.
        val tv = kotlin.math.tan(Math.toRadians(FOV / 2.0))
        val near = maxOf(0.0925 / (tv * aspect), 0.03 / tv).toFloat()
        val far = near * 2.4f
        val t = fly.coerceIn(0f, 1f)
        val d = far + (near - far) * t
        val el = 0.08f + 0.22f * t
        val ly = (-0.004 - 0.2 * d * tv).toFloat()
        val c = floatArrayOf(0f, ly, 0f)
        return floatArrayOf(0f, ly + kotlin.math.sin(el) * d, kotlin.math.cos(el) * d) to c
    }

    /** Where the world point (x, y, z) lands in a w x h view, in pixels from the top left. */
    fun project(x: Float, y: Float, z: Float, w: Float, h: Float, stage: Boolean = false, fly: Float = 1f): androidx.compose.ui.geometry.Offset {
        val (e, centre) = pose(w / h, stage, fly)
        val view = FloatArray(16); val proj = FloatArray(16); val vp = FloatArray(16)
        Matrix.setLookAtM(view, 0, e[0], e[1], e[2], centre[0], centre[1], centre[2], 0f, 1f, 0f)
        Matrix.perspectiveM(proj, 0, FOV, w / h, 0.01f, 5f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, vp, 0, floatArrayOf(x, y, z, 1f), 0)
        return androidx.compose.ui.geometry.Offset((out[0] / out[3] + 1f) / 2f * w, (1f - out[1] / out[3]) / 2f * h)
    }

    /** The LED of slot [i] (in the bezel ring, at the right of its opening). */
    fun led(i: Int) = floatArrayOf(slotX[i] + 0.024f, SLOT_Y, 0.0016f)

    /** Under slot [i]'s controller port: where the "this card is the one shown" line goes. */
    fun underPort(i: Int) = floatArrayOf(slotX[i], -0.0265f, 0.001f)
}

@Composable
fun Ps2Front3D(state: FrontState, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx -> FrontRenderer(ctx).textureView },
        update = { v -> (v.tag as? FrontRenderer)?.set(state) },
        onRelease = { v -> (v.tag as? FrontRenderer)?.destroy() },
        modifier = modifier,
    )
}

private class FrontRenderer(context: Context) : UiHelper.RendererCallback, Choreographer.FrameCallback {
    val textureView = TextureView(context).also { it.tag = this }
    private val engine = Engine.create()
    private val renderer = engine.createRenderer()
    private val scene = engine.createScene()
    private val view = engine.createView()
    private val camera = engine.createCamera(EntityManager.get().create())
    private val uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
    private val materials = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materials, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)
    private val sun = EntityManager.get().create()
    private val rim = EntityManager.get().create()
    private val indirect: IndirectLight
    private val front: FilamentAsset?
    private val cards: List<FilamentAsset>
    private var swapChain: SwapChain? = null
    private var state = FrontState(listOf(false, false), listOf(0f, 0f))
    private var width = 0
    private var height = 0
    private var scheduled = false
    private var destroyed = false

    init {
        view.setScene(scene)
        view.setCamera(camera)
        view.setBlendMode(View.BlendMode.TRANSLUCENT)
        view.setAntiAliasing(View.AntiAliasing.FXAA)
        renderer.setClearOptions(Renderer.ClearOptions().apply { clear = true })
        camera.setExposure(16f, 1f / 125f, 100f)
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1f, 0.98f, 0.95f).intensity(95_000f).direction(0.3f, -0.8f, -0.6f).castShadows(false)
            .build(engine, sun)
        scene.addEntity(sun)
        // A cool blue light from above and behind: it outlines the top edge and the ribs in the
        // app's blue, so the black console belongs to the screen instead of sitting on it.
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.55f, 0.75f, 1f).intensity(130_000f).direction(-0.2f, -0.9f, 0.4f).castShadows(false)
            .build(engine, rim)
        scene.addEntity(rim)
        indirect = IndirectLight.Builder().irradiance(1, floatArrayOf(0.78f, 0.84f, 1f)).intensity(24_000f).build(engine)
        scene.setIndirectLight(indirect)
        front = assetLoader.createAsset(Card3D.frontModel(context))?.also { a ->
            resourceLoader.loadResources(a); a.releaseSourceData(); scene.addEntities(a.entities)
        }
        cards = (0..1).mapNotNull {
            assetLoader.createAsset(Card3D.model(context))?.also { a ->
                resourceLoader.loadResources(a); a.releaseSourceData(); scene.addEntities(a.entities)
            }
        }
        uiHelper.setOpaque(false)
        uiHelper.setRenderCallback(this)
        uiHelper.attachTo(textureView)
    }

    fun set(next: FrontState) {
        if (next == state) return
        state = next
        request()
    }

    private fun request() {
        if (scheduled || destroyed) return
        scheduled = true
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onNativeWindowChanged(surface: Surface) {
        swapChain?.let { engine.destroySwapChain(it) }
        swapChain = engine.createSwapChain(surface, uiHelper.swapChainFlags)
        request()
    }

    override fun onDetachedFromSurface() {
        swapChain?.let { engine.destroySwapChain(it); engine.flushAndWait() }
        swapChain = null
    }

    override fun onResized(width: Int, height: Int) {
        this.width = width
        this.height = height
        view.viewport = Viewport(0, 0, width, height)
        val aspect = width.toDouble() / height.coerceAtLeast(1)
        camera.setProjection(FrontCamera.FOV.toDouble(), aspect, 0.005, 5.0, Camera.Fov.VERTICAL)
        request()
    }

    private val m = FloatArray(16)
    private val tmp = FloatArray(16)

    /** The LED's own material: dark when off, green (and glowing) while its card is held. */
    private fun setLed(i: Int, on: Float) {
        val a = front ?: return
        val rcm = engine.renderableManager
        for (e in a.getEntitiesByName("led${i + 1}")) {
            val ri = rcm.getInstance(e)
            if (ri == 0) continue
            val mi = rcm.getMaterialInstanceAt(ri, 0)
            val mat = mi.material
            if (mat.hasParameter("baseColorFactor"))
                mi.setParameter("baseColorFactor", 0.05f + 0.31f * on, 0.08f + 0.92f * on, 0.06f + 0.48f * on, 1f)
            if (mat.hasParameter("emissiveFactor")) mi.setParameter("emissiveFactor", 0.36f * on, 1f * on, 0.54f * on)
        }
    }

    override fun doFrame(frameTimeNanos: Long) {
        scheduled = false
        if (destroyed) return
        val sc = swapChain ?: return
        if (!uiHelper.isReadyToRender || width == 0) return
        val (e, c) = FrontCamera.pose(width.toFloat() / height.coerceAtLeast(1), state.stage, state.fly)
        camera.lookAt(e[0].toDouble(), e[1].toDouble(), e[2].toDouble(), c[0].toDouble(), c[1].toDouble(), c[2].toDouble(), 0.0, 1.0, 0.0)
        val tm = engine.transformManager
        cards.forEachIndexed { i, a ->
            val pull = state.pull.getOrElse(i) { 0f }
            val out = state.out.getOrElse(i) { 0f }
            // Lying in its opening, print up, connector into the console; an empty slot's card is
            // pushed all the way in, out of sight.
            val z = if (state.present.getOrElse(i) { false }) -0.029f + FrontCamera.CARD_OUT + pull * 0.006f + out * 0.05f else -0.09f
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, FrontCamera.slotX[i], FrontCamera.SLOT_Y + out * 0.012f, z)
            // A picked card comes out towards the viewer, tilting up as it leaves the slot.
            if (out > 0f) Matrix.rotateM(m, 0, -out * 28f, 1f, 0f, 0f)
            Matrix.rotateM(m, 0, 180f, 0f, 0f, 1f)
            Matrix.rotateM(m, 0, 90f, 1f, 0f, 0f)
            tm.setTransform(tm.getInstance(a.root), m)
            setLed(i, maxOf(pull, out))
        }
        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        } else request()
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        Choreographer.getInstance().removeFrameCallback(this)
        uiHelper.detach()
        (cards + listOfNotNull(front)).forEach { scene.removeEntities(it.entities); assetLoader.destroyAsset(it) }
        resourceLoader.destroy()
        assetLoader.destroy()
        materials.destroyMaterials()
        materials.destroy()
        engine.destroyEntity(sun)
        engine.destroyEntity(rim)
        engine.destroyIndirectLight(indirect)
        swapChain?.let { engine.destroySwapChain(it) }
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(camera.entity)
        EntityManager.get().destroy(camera.entity)
        engine.destroy()
    }
}
