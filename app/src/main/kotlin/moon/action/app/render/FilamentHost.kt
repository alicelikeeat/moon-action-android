package moon.action.app.render

import android.content.Context
import android.view.Choreographer
import android.view.Surface
import android.view.SurfaceView
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene as FScene
import com.google.android.filament.Skybox
import com.google.android.filament.SwapChain
import com.google.android.filament.ToneMapper
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper
import moon.action.game.math.Vec3
import moon.action.game.scene.Scene
import java.io.File

/** Something that owns a 3D scene and advances it every frame (home backdrop, battle, viewer…). */
interface Stage3D {
    val scene: Scene
    /** Advance by real seconds. */
    fun update(dt: Double)
}

/**
 * One Filament engine for the whole app, rendering the current [Stage3D] into a SurfaceView that sits behind the Compose UI.
 * Driven by Choreographer on the main thread.
 */
class FilamentHost(private val context: Context) : Choreographer.FrameCallback {
    companion object {
        init { com.google.android.filament.Filament.init() }
    }

    val engine: Engine = Engine.create(Engine.Backend.OPENGL)
    private val renderer: Renderer = engine.createRenderer()
    private val fscene: FScene = engine.createScene()
    private val view: View = engine.createView()
    private val cameraEntity = EntityManager.get().create()
    private val camera: Camera = engine.createCamera(cameraEntity)
    private val sun = EntityManager.get().create()
    private var ibl: IndirectLight? = null
    private var skybox: Skybox? = null
    private val materials = Materials(context, engine)
    private val textures = TextureCache(engine)
    private val meshes = MeshCache(engine)
    private val sync = SceneSync(engine, fscene, materials, textures, meshes, ::readModel)
    private var uiHelper: UiHelper? = null
    private var displayHelper: DisplayHelper? = null
    private var swapChain: SwapChain? = null
    private var width = 1
    private var height = 1
    private var lastFrame = 0L
    private var running = false
    private var lastSceneLighting: Scene? = null

    private var frames = 0L
    private var workSum = 0L
    private var workMax = 0L
    private var janks = 0
    private var updSum = 0L
    private var syncSum = 0L
    private var renderSum = 0L
    private var intervalSum = 0L
    private var skipped = 0

    /** Post-processing (tone mapping, bloom, FXAA). Off for GPUs without float render targets. */
    var postProcessing: Boolean
        get() = view.isPostProcessingEnabled
        set(v) { view.isPostProcessingEnabled = v }

    /** Current 3D content (null = black). */
    var stage: Stage3D? = null
    /** Called every frame after the stage updated (UI polling). */
    var onFrame: ((Double) -> Unit)? = null
    /** Viewport aspect (width / height). */
    val aspect: Double get() = width.toDouble() / height.coerceAtLeast(1)

    init {
        view.scene = fscene
        view.camera = camera
        view.isPostProcessingEnabled = GlProbe.caps.floatTargets
        view.antiAliasing = View.AntiAliasing.FXAA
        view.bloomOptions = view.bloomOptions.apply { enabled = true; strength = 0.12f; threshold = true }
        view.colorGrading = ColorGrading.Builder().toneMapper(ToneMapper.Linear()).build(engine)
        view.setShadowingEnabled(false)
        // GPU-bound devices: Filament lowers the render resolution (down to 60 %) when frames run late and upscales.
        view.dynamicResolutionOptions = view.dynamicResolutionOptions.apply {
            enabled = true; homogeneousScaling = true; minScale = 0.6f; maxScale = 1f; quality = View.QualityLevel.MEDIUM
        }
        camera.setExposure(1f, 1.2f, 100f)
        renderer.clearOptions = renderer.clearOptions.apply { clear = true; clearColor = floatArrayOf(0f, 0f, 0f, 1f) }
        LightManager.Builder(LightManager.Type.DIRECTIONAL).color(1f, 1f, 1f).intensity(3.14f).direction(0f, -1f, 0.5f).castShadows(false)
            .build(engine, sun)
        fscene.addEntity(sun)
    }

    /** Model files: "asset:models/aria.glb" (bundled) or an absolute path (imported). */
    private fun readModel(path: String): ByteArray? = try {
        if (path.startsWith("asset:")) context.assets.open(path.removePrefix("asset:")).use { it.readBytes() }
        else if (path.lowercase().endsWith(".fbx")) Native.convertFbx(path)
        else File(path).takeIf { it.exists() }?.readBytes()
    } catch (_: Exception) { null }

    fun attach(surfaceView: SurfaceView) {
        uiHelper?.detach()
        val ui = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
        ui.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface)
                displayHelper?.attach(renderer, surfaceView.display)
            }

            override fun onDetachedFromSurface() {
                displayHelper?.detach()
                swapChain?.let { engine.destroySwapChain(it); engine.flushAndWait() }
                swapChain = null
            }

            override fun onResized(w: Int, h: Int) {
                width = w; height = h
                view.viewport = Viewport(0, 0, w, h)
            }
        }
        ui.isOpaque = true
        ui.attachTo(surfaceView)
        uiHelper = ui
        displayHelper = DisplayHelper(context)
        start()
    }

    fun start() {
        if (running) return
        running = true
        lastFrame = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        Choreographer.getInstance().postFrameCallback(this)
        val workStart = System.nanoTime()
        val dt = if (lastFrame == 0L) 1.0 / 60 else ((frameTimeNanos - lastFrame) / 1e9).coerceIn(0.0, 0.1)
        lastFrame = frameTimeNanos
        val st = stage
        if (st != null) {
            try { st.update(dt) } catch (t: Throwable) { android.util.Log.e("MoonAction", "stage update", t) }
        }
        val tUpdate = System.nanoTime()
        onFrame?.invoke(dt)
        val sc = swapChain ?: return
        if (st != null) {
            applyLighting(st.scene)
            sync.sync(st.scene)
            val c = st.scene.camera
            camera.setProjection(c.fov, aspect, c.near, c.far, Camera.Fov.VERTICAL)
            camera.lookAt(c.position.x, c.position.y, c.position.z, c.target.x, c.target.y, c.target.z, 0.0, 1.0, 0.0)
        } else sync.clear()
        val tSync = System.nanoTime()
        updSum += (tUpdate - workStart) / 1000; syncSum += (tSync - tUpdate) / 1000
        // Frame stats: main-thread work per frame (update + sync) and janks (frame interval > 25 ms).
        val work = (System.nanoTime() - workStart) / 1000
        workSum += work; workMax = maxOf(workMax, work)
        if (dt > 0.025) janks++
        intervalSum += (dt * 1e6).toLong()
        if (++frames % 180 == 0L) {
            android.util.Log.i("MoonAction", "frame $frames ${width}x$height stage=${st?.javaClass?.simpleName} renderables=${fscene.renderableCount} " +
                "pp=${view.isPostProcessingEnabled} work avg ${workSum / 180} µs (update ${updSum / 180} sync ${syncSum / 180} render ${renderSum / 180}) " +
                "max $workMax µs interval ${intervalSum / 180} µs janks $janks/180 skippedRender $skipped particles ${"%.2f".format(moon.action.game.scene.ParticleSettings.density)}")
            // Adaptive quality: fewer particles while the frame rate stays low (< ~40 fps), back up when it recovers.
            val avgInterval = intervalSum / 180
            val pd = moon.action.game.scene.ParticleSettings.density
            moon.action.game.scene.ParticleSettings.density = when {
                avgInterval > 25_000 -> maxOf(0.35, pd * 0.7)
                avgInterval < 18_500 -> minOf(1.0, pd * 1.25)
                else -> pd
            }
            workSum = 0; workMax = 0; janks = 0; updSum = 0; syncSum = 0; renderSum = 0; intervalSum = 0; skipped = 0
        }
        val tr = System.nanoTime()
        if (renderer.beginFrame(sc, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        } else skipped++
        renderSum += (System.nanoTime() - tr) / 1000
    }

    private fun applyLighting(s: Scene) {
        if (lastSceneLighting === s) return
        lastSceneLighting = s
        val lm = engine.lightManager
        val li = lm.getInstance(sun)
        val d = s.sunDirection
        lm.setDirection(li, d.x.toFloat(), d.y.toFloat(), d.z.toFloat())
        lm.setColor(li, lin(s.sunColor.r), lin(s.sunColor.g), lin(s.sunColor.b))
        lm.setIntensity(li, (3.14 * s.sunIntensity).toFloat())
        ibl?.let { engine.destroyIndirectLight(it) }
        val a = s.ambient
        val k = 0.9 * s.ambientIntensity
        ibl = IndirectLight.Builder().irradiance(1, floatArrayOf(lin(a.r) * k.toFloat(), lin(a.g) * k.toFloat(), lin(a.b) * k.toFloat()))
            .intensity(1f).build(engine)
        fscene.indirectLight = ibl
        skybox?.let { engine.destroySkybox(it) }
        skybox = Skybox.Builder().color(lin(s.background.r), lin(s.background.g), lin(s.background.b), 1f).build(engine)
        fscene.skybox = skybox
        view.bloomOptions = view.bloomOptions.apply { strength = (0.08 + s.bloom * 0.25).toFloat() }
    }

    fun destroy() {
        stop()
        sync.clear()
        uiHelper?.detach()
        swapChain?.let { engine.destroySwapChain(it) }
        meshes.destroy()
        textures.destroy()
        materials.destroy()
        ibl?.let { engine.destroyIndirectLight(it) }
        skybox?.let { engine.destroySkybox(it) }
        engine.destroyEntity(sun)
        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(fscene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }

    @Suppress("unused")
    private fun v(x: Vec3) = x
}
