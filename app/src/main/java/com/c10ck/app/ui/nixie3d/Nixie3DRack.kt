package com.c10ck.app.ui.nixie3d

import android.content.Context
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.c10ck.app.model.NixieDotStyle
import com.c10ck.app.model.NixieTubeState
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.FilamentInstance
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.tan

private object FilamentRuntimeInitializer {
    @Volatile
    private var initialized = false

    fun ensureInitialized() {
        if (!initialized) {
            synchronized(this) {
                if (!initialized) {
                    Filament.init()
                    Gltfio.init()
                    Utils.init()
                    initialized = true
                }
            }
        }
    }
}

class TiltState(
    @Volatile var yaw: Float = 0f,
    @Volatile var pitch: Float = 0f
)

private class TubeEntityMapping(
    val glowEntities: Map<Char, Int>,
    val dotEntity: Int,
    val unlitMat: MaterialInstance?,
    val litMat: MaterialInstance?,
    val dimDotMat: MaterialInstance?
)

private class NixieFilamentScene(context: Context) {

    companion object {
        private const val TUBE_COUNT = 8
        private const val CLUSTER_LIGHT_COUNT = 4
        private const val TUBE_SPACING = 0.215f
        private const val FIRST_TUBE_X = -0.7525f
        private const val HORIZONTAL_FOV_DEG = 38.0
    }

    private val engine: Engine
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val camera: Camera
    private val colorGrading: ColorGrading
    private val indirectLight: IndirectLight
    private val uiHelper: UiHelper

    private val materialProvider: UbershaderProvider
    private val assetLoader: AssetLoader
    private val resourceLoader: ResourceLoader

    private var tubeAsset: FilamentAsset? = null
    private var chassisAsset: FilamentAsset? = null
    private val tubeMappings = ArrayList<TubeEntityMapping>(TUBE_COUNT)
    private val pointLightEntities = IntArray(CLUSTER_LIGHT_COUNT)
    private val extraLightEntities = ArrayList<Int>(1)

    private var swapChain: SwapChain? = null
    private var viewportAspect: Double = 2.0

    private val lastTubeStates = Array<NixieTubeState?>(TUBE_COUNT) { null }
    private val tubeBrightness = FloatArray(TUBE_COUNT)

    // Smoothed camera orbit angles (radians)
    private var currentYawRad = 0f
    private var currentPitchRad = 0.04f
    @Volatile
    var dragYawNorm = 0f
    @Volatile
    var dragPitchNorm = 0f
    @Volatile
    var isDragging = false

    init {
        FilamentRuntimeInitializer.ensureInitialized()

        engine = Engine.create()
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        val cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity)

        renderer.clearOptions = renderer.clearOptions.apply {
            clear = true
            clearColor = floatArrayOf(0f, 0f, 0f, 1f)
        }

        colorGrading = ColorGrading.Builder()
            .toneMapping(ColorGrading.ToneMapping.ACES)
            .build(engine)

        view.apply {
            this.camera = this@NixieFilamentScene.camera
            this.scene = this@NixieFilamentScene.scene
            this.colorGrading = this@NixieFilamentScene.colorGrading
            setShadowingEnabled(false)
            antiAliasing = View.AntiAliasing.FXAA
            bloomOptions = View.BloomOptions().apply {
                enabled = true
                strength = 0.28f
                levels = 5
                resolution = 320
                quality = View.QualityLevel.MEDIUM
                threshold = true
                blendMode = View.BloomOptions.BlendMode.ADD
            }
        }

        camera.setExposure(2.8f, 1f / 60f, 100f)

        // Subtle warm ambient diffuse light (1-band SH = 3 floats)
        indirectLight = IndirectLight.Builder()
            .intensity(320f)
            .irradiance(1, floatArrayOf(0.18f, 0.14f, 0.12f))
            .build(engine)
        scene.indirectLight = indirectLight

        setupStudioAndTubeLights()

        materialProvider = UbershaderProvider(engine)
        assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
        resourceLoader = ResourceLoader(engine)

        loadModels(context.applicationContext)

        uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
            isOpaque = true
            renderCallback = object : UiHelper.RendererCallback {
                override fun onNativeWindowChanged(surface: Surface) {
                    swapChain?.let { engine.destroySwapChain(it) }
                    swapChain = engine.createSwapChain(surface)
                }

                override fun onDetachedFromSurface() {
                    swapChain?.let {
                        engine.destroySwapChain(it)
                        swapChain = null
                    }
                }

                override fun onResized(width: Int, height: Int) {
                    if (width <= 0 || height <= 0) return
                    view.viewport = Viewport(0, 0, width, height)
                    viewportAspect = width.toDouble() / height.toDouble()
                    val isLargeViewport = width.toLong() * height.toLong() > 900_000L
                    view.dynamicResolutionOptions = View.DynamicResolutionOptions().apply {
                        enabled = isLargeViewport
                        minScale = 0.78f
                        maxScale = 1.0f
                        quality = View.QualityLevel.MEDIUM
                    }
                    camera.setProjection(
                        HORIZONTAL_FOV_DEG,
                        viewportAspect,
                        0.1,
                        20.0,
                        Camera.Fov.HORIZONTAL
                    )
                }
            }
        }
    }

    fun attachTo(textureView: TextureView) {
        uiHelper.attachTo(textureView)
    }

    private fun setupStudioAndTubeLights() {
        val em = EntityManager.get()

        // Single directional studio key light for glass specular & chassis bevels
        val keyLight = em.create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.92f, 0.90f, 0.96f)
            .intensity(2200f)
            .direction(0.35f, -0.68f, -0.64f)
            .build(engine, keyLight)
        scene.addEntity(keyLight)
        extraLightEntities.add(keyLight)

        // 4 clustered internal neon orange point lights (1 per adjacent tube pair)
        for (pair in 0 until CLUSTER_LIGHT_COUNT) {
            val pt = em.create()
            val tx = FIRST_TUBE_X + (pair * 2 + 0.5f) * TUBE_SPACING
            LightManager.Builder(LightManager.Type.POINT)
                .color(1.0f, 0.38f, 0.03f)
                .intensity(0f)
                .position(tx, -0.01f, 0.03f)
                .falloff(0.95f)
                .build(engine, pt)
            scene.addEntity(pt)
            pointLightEntities[pair] = pt
        }
    }

    private fun loadModels(appContext: Context) {
        val rm = engine.renderableManager
        val tm = engine.transformManager

        val chassisBytes = appContext.assets.open("models/nixie_chassis.glb").use { it.readBytes() }
        chassisAsset = assetLoader.createAsset(ByteBuffer.wrap(chassisBytes))?.also { asset ->
            resourceLoader.loadResources(asset)
            asset.releaseSourceData()
            scene.addEntities(asset.entities)
        }

        val tubeBytes = appContext.assets.open("models/nixie_in14.glb").use { it.readBytes() }
        val instances = arrayOfNulls<FilamentInstance>(TUBE_COUNT)
        val asset = assetLoader.createInstancedAsset(ByteBuffer.wrap(tubeBytes), instances)
        tubeAsset = asset
        if (asset != null) {
            resourceLoader.loadResources(asset)
            asset.releaseSourceData()

            for (i in 0 until TUBE_COUNT) {
                val instance = instances[i] ?: continue
                val tx = FIRST_TUBE_X + i * TUBE_SPACING
                val ti = tm.getInstance(instance.root)
                if (ti != 0) {
                    tm.setTransform(
                        ti,
                        floatArrayOf(
                            1f, 0f, 0f, 0f,
                            0f, 1f, 0f, 0f,
                            0f, 0f, 1f, 0f,
                            tx, 0f, 0f, 1f
                        )
                    )
                }
                scene.addEntities(instance.entities)

                val glowMap = HashMap<Char, Int>(10)
                var dotEntity = 0
                var unlitMat: MaterialInstance? = null
                var litMat: MaterialInstance? = null
                var dimDotMat: MaterialInstance? = null

                for (entity in instance.entities) {
                    val name = asset.getName(entity) ?: continue
                    val ri = if (rm.hasComponent(entity)) rm.getInstance(entity) else 0
                    val mat = if (ri != 0 && rm.getPrimitiveCount(ri) > 0) {
                        rm.getMaterialInstanceAt(ri, 0)
                    } else {
                        null
                    }
                    when {
                        name.startsWith("glow_") && name.length == 6 -> {
                            val ch = name[5]
                            glowMap[ch] = entity
                            if (ri != 0) {
                                rm.setLayerMask(ri, 0xFF, 0x00)
                            }
                        }
                        name == "cathode_stack_unlit" -> {
                            if (unlitMat == null) unlitMat = mat
                        }
                        name == "dot_center" -> {
                            dotEntity = entity
                            if (unlitMat == null) unlitMat = mat
                        }
                        name == "mat_holder_lit" -> litMat = mat
                        name == "mat_holder_dim" -> dimDotMat = mat
                    }
                }

                tubeMappings.add(
                    TubeEntityMapping(
                        glowEntities = glowMap,
                        dotEntity = dotEntity,
                        unlitMat = unlitMat,
                        litMat = litMat,
                        dimDotMat = dimDotMat
                    )
                )
            }
        }
    }

    fun updateTubes(tubes: List<NixieTubeState>) {
        val rm = engine.renderableManager
        val count = minOf(TUBE_COUNT, tubeMappings.size)
        for (i in 0 until count) {
            val next = tubes.getOrNull(i) ?: NixieTubeState()
            val prev = lastTubeStates[i]
            if (prev == next) continue
            lastTubeStates[i] = next

            val mapping = tubeMappings[i]

            // Toggle visibility layer mask on the 10 neon plasma glow meshes
            for ((digitChar, entity) in mapping.glowEntities) {
                val ri = rm.getInstance(entity)
                if (ri != 0) {
                    rm.setLayerMask(ri, 0xFF, if (digitChar == next.digit) 0x01 else 0x00)
                }
            }

            // Update internal decimal dot cathode material
            val unlit = mapping.unlitMat
            if (mapping.dotEntity != 0 && unlit != null) {
                val lit = mapping.litMat ?: unlit
                val dim = mapping.dimDotMat ?: lit
                val ri = rm.getInstance(mapping.dotEntity)
                if (ri != 0) {
                    val dotMat = when {
                        next.dotStyle == NixieDotStyle.NONE || next.dotAlpha <= 0.05f -> unlit
                        next.dotAlpha > 0.55f -> lit
                        else -> dim
                    }
                    rm.setMaterialInstanceAt(ri, 0, dotMat)
                }
            }

            tubeBrightness[i] = when {
                next.digit != null -> 22.0f
                next.dotStyle != NixieDotStyle.NONE && next.dotAlpha > 0.55f -> 7.5f
                next.dotStyle != NixieDotStyle.NONE && next.dotAlpha > 0.05f -> 2.5f
                else -> 0.0f
            }
        }
    }

    fun render(frameTimeNanos: Long, tiltState: TiltState) {
        val activeSwapChain = swapChain ?: return
        if (!uiHelper.isReadyToRender) return

        val tiltYawNorm = tiltState.yaw
        val tiltPitchNorm = tiltState.pitch

        if (!isDragging) {
            dragYawNorm += (0f - dragYawNorm) * 0.10f
            dragPitchNorm += (0f - dragPitchNorm) * 0.10f
        }

        val combinedYawRad = (tiltYawNorm.coerceIn(-1f, 1f) * 0.26f) + (dragYawNorm.coerceIn(-1f, 1f) * 0.45f)
        val combinedPitchRad = (tiltPitchNorm.coerceIn(-1f, 1f) * 0.18f) + (dragPitchNorm.coerceIn(-1f, 1f) * 0.30f) + 0.04f

        currentYawRad += (combinedYawRad - currentYawRad) * 0.22f
        currentPitchRad += (combinedPitchRad - currentPitchRad) * 0.22f

        val halfFovRad = Math.toRadians(HORIZONTAL_FOV_DEG * 0.5)
        val tanHalf = tan(halfFovRad)
        val distanceForWidth = (1.03 / tanHalf).toFloat()
        val distanceForHeight = ((0.41 * viewportAspect) / tanHalf).toFloat()
        val radius = max(distanceForWidth, distanceForHeight)

        // Smooth sub-pixel AMOLED burn-in micro-drift inside Filament camera (no Compose relayout overhead)
        val driftPhase = (frameTimeNanos * 1e-9) * (2.0 * Math.PI / 120.0)
        val driftX = 0.015 * cos(driftPhase)
        val driftY = 0.010 * sin(driftPhase)

        val centerY = -0.028 + driftY
        val cosPitch = cos(currentPitchRad.toDouble())
        val eyeX = driftX + radius * sin(currentYawRad.toDouble()) * cosPitch
        val eyeY = centerY + radius * sin(currentPitchRad.toDouble())
        val eyeZ = radius * cos(currentYawRad.toDouble()) * cosPitch

        camera.lookAt(eyeX, eyeY, eyeZ, driftX, centerY, 0.0, 0.0, 1.0, 0.0)

        // Subtle organic neon flicker on 4 clustered internal point lights
        val tSec = frameTimeNanos * 1e-9f
        val lm = engine.lightManager
        for (pair in 0 until CLUSTER_LIGHT_COUNT) {
            val baseIntensity = max(tubeBrightness[pair * 2], tubeBrightness[pair * 2 + 1])
            val li = lm.getInstance(pointLightEntities[pair])
            if (li != 0) {
                val modulated = if (baseIntensity > 0f) {
                    val flicker = 0.965f + 0.035f * sin(tSec * 24f + pair * 1.9f)
                    baseIntensity * flicker
                } else {
                    0f
                }
                lm.setIntensity(li, modulated)
            }
        }

        if (renderer.beginFrame(activeSwapChain, frameTimeNanos)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    fun destroy() {
        uiHelper.detach()
        swapChain?.let {
            engine.destroySwapChain(it)
            swapChain = null
        }

        val em = EntityManager.get()
        for (pt in pointLightEntities) {
            if (pt != 0) {
                scene.removeEntity(pt)
                engine.destroyEntity(pt)
                em.destroy(pt)
            }
        }
        for (lt in extraLightEntities) {
            if (lt != 0) {
                scene.removeEntity(lt)
                engine.destroyEntity(lt)
                em.destroy(lt)
            }
        }

        tubeAsset?.let { asset ->
            scene.removeEntities(asset.entities)
            assetLoader.destroyAsset(asset)
            tubeAsset = null
        }
        chassisAsset?.let { asset ->
            scene.removeEntities(asset.entities)
            assetLoader.destroyAsset(asset)
            chassisAsset = null
        }

        resourceLoader.destroy()
        assetLoader.destroy()
        materialProvider.destroy()

        engine.destroyIndirectLight(indirectLight)
        engine.destroyColorGrading(colorGrading)

        val cameraEntity = camera.entity
        engine.destroyCameraComponent(cameraEntity)
        em.destroy(cameraEntity)

        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyRenderer(renderer)
        engine.destroy()
    }
}

@Composable
fun Nixie3DRack(
    tubes: List<NixieTubeState>,
    tiltState: TiltState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val filamentScene = remember(context) { NixieFilamentScene(context) }

    LaunchedEffect(tubes) {
        filamentScene.updateTubes(tubes)
    }

    DisposableEffect(lifecycleOwner, filamentScene) {
        val choreographer = Choreographer.getInstance()
        var active = false

        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!active) return
                choreographer.postFrameCallback(this)
                filamentScene.render(frameTimeNanos, tiltState)
            }
        }

        fun startLoop() {
            if (!active) {
                active = true
                choreographer.postFrameCallback(frameCallback)
            }
        }

        fun stopLoop() {
            active = false
            choreographer.removeFrameCallback(frameCallback)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> startLoop()
                Lifecycle.Event.ON_PAUSE -> stopLoop()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startLoop()
        }

        onDispose {
            stopLoop()
            lifecycleOwner.lifecycle.removeObserver(observer)
            filamentScene.destroy()
        }
    }

    Box(
        modifier = modifier.pointerInput(filamentScene) {
            detectDragGestures(
                onDragStart = { filamentScene.isDragging = true },
                onDragEnd = { filamentScene.isDragging = false },
                onDragCancel = { filamentScene.isDragging = false }
            ) { change, dragAmount ->
                change.consume()
                filamentScene.dragYawNorm =
                    (filamentScene.dragYawNorm - dragAmount.x / 320f).coerceIn(-1f, 1f)
                filamentScene.dragPitchNorm =
                    (filamentScene.dragPitchNorm + dragAmount.y / 320f).coerceIn(-1f, 1f)
            }
        }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).also { tv ->
                    filamentScene.attachTo(tv)
                }
            }
        )
    }
}
