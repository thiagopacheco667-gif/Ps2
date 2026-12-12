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

    fun model(context: Context): ByteBuffer {
        val bytes = glb ?: context.assets.open("models/ps2_memory_card.glb").use { it.readBytes() }.also { glb = it }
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
