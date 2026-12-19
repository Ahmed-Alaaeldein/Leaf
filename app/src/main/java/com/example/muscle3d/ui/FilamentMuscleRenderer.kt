package com.example.muscle3d.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Trace
import android.util.Log
import android.view.Choreographer
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.SurfaceView
import android.view.TextureView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.example.muscle3d.domain.AndroidMemorySnapshotProvider
import com.example.muscle3d.domain.CameraTarget
import com.example.muscle3d.domain.FrameTimeWindow
import com.example.muscle3d.domain.GlbMeshNode
import com.example.muscle3d.domain.Managed3dSession
import com.example.muscle3d.domain.Muscle3dBackendOps
import com.example.muscle3d.domain.Muscle3dEntityMappingResult
import com.example.muscle3d.domain.Muscle3dEntityNodeMapper
import com.example.muscle3d.domain.Muscle3dGestureDebugState
import com.example.muscle3d.domain.Muscle3dGestureDebugThrottle
import com.example.muscle3d.domain.Muscle3dGesturePublishReason
import com.example.muscle3d.domain.Muscle3dMeshStyle
import com.example.muscle3d.domain.Muscle3dPanMath
import com.example.muscle3d.domain.Muscle3dSessionCoordinator
import com.example.muscle3d.domain.Muscle3dSessionResetController
import com.example.muscle3d.domain.PanHalfExtents
import com.example.settings.ui.StackSampleAggregator
import com.example.settings.ui.StackSampleFrame
import com.example.settings.ui.TabSwitchDiagnosticsTracker
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.MaterialInstance
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.MaterialProvider
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Production Filament-backed [Muscle3dViewportFactory].
 *
 * Condition 3: Single session creation path — this composable is mounted only while the hosting
 * lifecycle is `RESUMED` (via [ResumedOnly3dViewportHost]), so composition mount/unmount is the
 * sole lifecycle path creating and destroying [FilamentMuscleSession].
 *
 * Condition 4: GLB bytes are read on [Dispatchers.IO] into a local [ByteBuffer] only to feed
 * Filament's `createAsset`; never retained in `remember`, Compose state, or a ViewModel.
 *
 * Only instantiated in production UI; never loaded or constructed during Robolectric unit tests.
 */
/**
 * Process-scoped holder (F3) owning the heavy surface-independent Filament objects:
 * [Engine], [MaterialProvider] (`UbershaderProvider`), [AssetLoader], [ResourceLoader],
 * [Renderer], [Scene], [View], [Camera], lighting entities, and the parsed [FilamentAsset].
 *
 * Surface-bound objects (`SurfaceView`, `SwapChain`, `UiHelper`, `DisplayHelper`) remain owned
 * per visit by [FilamentMuscleSession] and are destroyed on tab/screen exit.
 */
object Muscle3dEngineHolder {
    const val PERF_TAG = "Muscle3dPerf"

    internal class RetainedBundle(
        val engine: Engine,
        val renderer: Renderer,
        val scene: Scene,
        val view: View,
        val camera: Camera,
        val cameraEntity: Int,
        val keyLightEntity: Int,
        val indirectLight: IndirectLight,
        val materialProvider: MaterialProvider,
        val assetLoader: AssetLoader,
        val resourceLoader: ResourceLoader,
        var filamentAsset: FilamentAsset? = null,
        var loadedAssetKey: String? = null,
        var modelPanHalfExtents: PanHalfExtents = PanHalfExtents(),
        var lastScreenName: String = "Lab",
        var appliedLightingMode: FilamentEditorialStyleHelper.LightingMode? = null,
        var nativeBaseColorsByNodePrim: Map<Long, Int>? = null
    )

    @Volatile
    private var retained: RetainedBundle? = null
    @Volatile
    private var filamentInitialized: Boolean = false
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val screenEntryTimesMs = ConcurrentHashMap<String, Long>()

    internal fun assetKeyFor(state: Muscle3dViewportState): String {
        val payload = state.glbPayload
        return if (payload != null) "payload:${payload.loadId}" else "asset:${state.glbAssetPath}"
    }

    fun markScreenEntered(screenName: String, fromTap: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (fromTap) {
            screenEntryTimesMs[screenName] = now
            return
        }
        val existing = screenEntryTimesMs[screenName]
        if (existing == null || (now - existing) > 2_000L) {
            screenEntryTimesMs[screenName] = now
        }
    }

    internal fun consumeScreenEntryTimeMs(screenName: String, maxAgeMs: Long = 10_000L): Long? {
        val ts = screenEntryTimesMs.remove(screenName) ?: return null
        val age = SystemClock.elapsedRealtime() - ts
        return if (age in 0L..maxAgeMs) ts else null
    }

    fun hasRetainedBundle(): Boolean = retained != null

    internal fun needsNativeBaseColors(state: Muscle3dViewportState): Boolean =
        retained?.let { state.effectivePalette()?.isEditorial == true && it.nativeBaseColorsByNodePrim == null } == true

    internal fun cacheNativeBaseColors(colors: Map<Long, Int>) {
        retained?.nativeBaseColorsByNodePrim = colors
    }

    fun isHitFor(state: Muscle3dViewportState): Boolean {
        val bundle = retained ?: return false
        return bundle.engine.isValid &&
            bundle.filamentAsset != null &&
            bundle.loadedAssetKey == assetKeyFor(state)
    }

    internal fun acquireOrCreate(screenName: String): RetainedBundle {
        val existing = retained
        if (existing != null && existing.engine.isValid) {
            existing.lastScreenName = screenName
            return existing
        }
        if (existing != null) {
            release("invalid_engine")
        }

        val t0 = SystemClock.elapsedRealtime()
        Trace.beginSection("Muscle3d:engine_setup")
        val created = try {
            ensureFilamentInitialized()
            val eng = Engine.create()
            val renderer = eng.createRenderer()
            val scene = eng.createScene()
            val view = eng.createView()

            val camEntity = EntityManager.get().create()
            val cam = eng.createCamera(camEntity)
            view.scene = scene
            view.camera = cam
            view.isPostProcessingEnabled = true

            val lightEntity = EntityManager.get().create()
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .color(1.0f, 0.98f, 0.95f)
                .intensity(95_000f)
                .direction(-0.45f, -0.7f, -0.55f)
                .castShadows(false)
                .build(eng, lightEntity)
            scene.addEntity(lightEntity)

            val irradianceSh = floatArrayOf(
                0.78f, 0.78f, 0.80f,
                0.16f, 0.16f, 0.18f,
                0.05f, 0.05f, 0.06f,
                0.08f, 0.07f, 0.07f,
                0.00f, 0.00f, 0.00f,
                0.00f, 0.00f, 0.00f,
                0.02f, 0.02f, 0.02f,
                0.00f, 0.00f, 0.00f,
                0.01f, 0.01f, 0.01f
            )
            val ibl = IndirectLight.Builder()
                .irradiance(3, irradianceSh)
                .intensity(32_000f)
                .build(eng)
            scene.indirectLight = ibl

            val provider = UbershaderProvider(eng)
            val loader = AssetLoader(eng, provider, EntityManager.get())
            val resLoader = ResourceLoader(eng, true)

            RetainedBundle(
                engine = eng,
                renderer = renderer,
                scene = scene,
                view = view,
                camera = cam,
                cameraEntity = camEntity,
                keyLightEntity = lightEntity,
                indirectLight = ibl,
                materialProvider = provider,
                assetLoader = loader,
                resourceLoader = resLoader,
                lastScreenName = screenName
            )
        } finally {
            Trace.endSection()
        }
        retained = created
        val setupMs = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(0L)
        Log.i(PERF_TAG, "Muscle3dPerf event=engine_setup ms=$setupMs screen=$screenName")
        return created
    }

    internal fun destroyHeldAsset(bundle: RetainedBundle) {
        val asset = bundle.filamentAsset ?: return
        for (entity in asset.renderableEntities) {
            bundle.scene.removeEntity(entity)
        }
        bundle.assetLoader.destroyAsset(asset)
        bundle.filamentAsset = null
        bundle.loadedAssetKey = null
    }

    fun release(reason: String) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { release(reason) }
            return
        }
        if (retained == null && !Muscle3dSessionCoordinator.shared.hasActiveSession()) {
            return
        }
        val t0 = SystemClock.elapsedRealtime()
        Muscle3dSessionCoordinator.shared.activeSessionOrNull()?.destroy()
        val bundle = retained ?: return
        retained = null
        val eng = bundle.engine

        destroyHeldAsset(bundle)
        bundle.resourceLoader.destroy()
        bundle.assetLoader.destroy()
        bundle.materialProvider.destroyMaterials()
        bundle.materialProvider.destroy()

        bundle.scene.indirectLight = null
        eng.destroyIndirectLight(bundle.indirectLight)

        bundle.scene.removeEntity(bundle.keyLightEntity)
        eng.destroyEntity(bundle.keyLightEntity)
        EntityManager.get().destroy(bundle.keyLightEntity)

        eng.destroyView(bundle.view)
        eng.destroyScene(bundle.scene)
        eng.destroyCameraComponent(bundle.cameraEntity)
        EntityManager.get().destroy(bundle.cameraEntity)
        eng.destroyRenderer(bundle.renderer)
        eng.destroy()

        val releaseMs = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(0L)
        Log.i(PERF_TAG, "Muscle3dPerf event=RELEASED($reason) ms=$releaseMs screen=${bundle.lastScreenName}")
    }

    internal inline fun perfFromSuffix(): String {
        if (!TabSwitchDiagnosticsTracker.isDeveloperOptionsUnlocked) return ""
        val trace = Throwable().stackTrace
        val frames = trace.map { element ->
            StackSampleFrame(
                className = element.className.orEmpty(),
                methodName = element.methodName.orEmpty(),
                lineNumber = element.lineNumber
            )
        }
        return " from=${StackSampleAggregator.formatCallChain(frames, maxFrames = 3)}"
    }

    private fun ensureFilamentInitialized() {
        if (!filamentInitialized) {
            synchronized(this) {
                if (!filamentInitialized) {
                    Utils.init()
                    filamentInitialized = true
                }
            }
        }
    }
}

object FilamentMuscleViewportFactory : Muscle3dViewportFactory {
    override fun isWarmHit(state: Muscle3dViewportState): Boolean =
        Muscle3dEngineHolder.isHitFor(state)

    override fun onHostEntered(screenName: String) {
        Muscle3dEngineHolder.markScreenEntered(screenName, fromTap = false)
    }

    @Composable
    override fun Render(
        state: Muscle3dViewportState,
        callbacks: Muscle3dViewportCallbacks,
        modifier: Modifier
    ) {
        val latestState by rememberUpdatedState(state)
        val latestCallbacks by rememberUpdatedState(callbacks)
        val context = LocalContext.current
        val useTextureView = LocalMuscle3dUseTextureView.current
        val viewportView: android.view.View = remember(useTextureView) {
            if (useTextureView) TextureView(context) else SurfaceView(context)
        }

        key(viewportView) {
            var session by remember { mutableStateOf<FilamentMuscleSession?>(null) }

            AndroidView(
                factory = { viewportView },
                modifier = modifier
                    .fillMaxSize()
                    .testTag("muscle_3d_filament_surface")
            )

            // Single cleanup path: leaving composition (e.g. RESUMED -> STARTED) or flipping view type
            // destroys this view's session once immediately.
            DisposableEffect(viewportView) {
                onDispose {
                    session?.destroy()
                    session = null
                }
            }

            // Single creation path: reuse held Engine+asset immediately on HIT, or read GLB bytes off-main on MISS.
            LaunchedEffect(viewportView) {
                val view = viewportView
                val initial = latestState
                val isHit = Muscle3dEngineHolder.isHitFor(initial)
                val fromSuffix = Muscle3dEngineHolder.perfFromSuffix()
                Log.i(
                    Muscle3dEngineHolder.PERF_TAG,
                    "Muscle3dPerf event=${if (isHit) "HIT" else "MISS"} ms=0 screen=${initial.screenName}$fromSuffix"
                )

                val localBuffer: ByteBuffer?
                val localNativeColors: Map<Long, Int>?
                if (isHit) {
                    localBuffer = null
                    localNativeColors = null
                    ensureNativeColorsCachedOffMain(view.context.applicationContext, initial)
                } else {
                    val loaded = try {
                        loadGlbDirectBufferOffMain(view.context.applicationContext, initial)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        latestCallbacks.onRendererError()
                        return@LaunchedEffect
                    }
                    localBuffer = loaded?.first
                    localNativeColors = loaded?.second
                }
                if (!isHit && localBuffer == null) {
                    latestCallbacks.onRendererError()
                    return@LaunchedEffect
                }

                currentCoroutineContext().ensureActive()
                val created = FilamentMuscleSession(
                    viewportView = view,
                    initialState = latestState,
                    initialDirectBuffer = localBuffer,
                    initialNativeBaseColors = localNativeColors,
                    onMeshPicked = { nodeIndex -> latestCallbacks.onMeshPicked(nodeIndex) },
                    onFrameTimeAverageUpdated = { avgMs -> latestCallbacks.onFrameTimeAverageUpdated(avgMs) },
                    onGestureDebugUpdated = { debug -> latestCallbacks.onGestureDebugUpdated(debug) },
                    onRendererReady = { gpuMs, memBytes -> latestCallbacks.onRendererReady(gpuMs, memBytes) },
                    onRendererError = { latestCallbacks.onRendererError() }
                )
                session = created
            }

            LaunchedEffect(
                session,
                state.glbPayload,
                state.glbAssetPath,
                state.selectedNodeIndex,
                state.visibleNodeIndices,
                state.backgroundColorArgb,
                state.highlightColorArgb,
                state.resetCameraTrigger,
                state.renderMode,
                state.studioPalette,
                state.initialYawRad
            ) {
                val activeSession = session ?: return@LaunchedEffect
                val view = viewportView
                if (activeSession.needsAssetReload(state)) {
                    val reloaded = try {
                        loadGlbDirectBufferOffMain(view.context.applicationContext, state)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        latestCallbacks.onRendererError()
                        return@LaunchedEffect
                    }
                    if (reloaded == null) {
                        latestCallbacks.onRendererError()
                        return@LaunchedEffect
                    }
                    currentCoroutineContext().ensureActive()
                    activeSession.applyState(state, reloaded.first, reloaded.second)
                } else {
                    ensureNativeColorsCachedOffMain(view.context.applicationContext, state)
                    activeSession.applyState(state, reloadDirectBuffer = null)
                }
            }
        }
    }

    private suspend fun ensureNativeColorsCachedOffMain(appContext: Context, state: Muscle3dViewportState) {
        if (!Muscle3dEngineHolder.needsNativeBaseColors(state)) return
        try {
            loadGlbDirectBufferOffMain(appContext, state)?.second?.let { Muscle3dEngineHolder.cacheNativeBaseColors(it) }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
        }
    }

    private suspend fun loadGlbDirectBufferOffMain(
        appContext: Context,
        state: Muscle3dViewportState
    ): Pair<ByteBuffer, Map<Long, Int>?>? = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val payloadBytes = state.glbPayload?.bytes
        val direct = if (payloadBytes != null) {
            ByteBuffer.allocateDirect(payloadBytes.size).order(ByteOrder.nativeOrder()).put(payloadBytes).apply { rewind() }
        } else {
            val out = ByteArrayOutputStream(64 * 1024)
            val chunk = ByteArray(64 * 1024)
            appContext.assets.open(state.glbAssetPath).use { input ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(chunk)
                    if (read < 0) break
                    if (read > 0) out.write(chunk, 0, read)
                }
            }
            currentCoroutineContext().ensureActive()
            val bytes = out.toByteArray()
            if (bytes.isEmpty()) return@withContext null
            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { rewind() }
        }
        val nativeColors = if (state.effectivePalette()?.isEditorial == true) {
            com.example.muscle3d.domain.GlbMaterialColorReader.extractNodePrimBaseColors(direct)
        } else {
            null
        }
        direct.rewind()
        Pair(direct, nativeColors)
    }
}

/**
 * Self-contained Filament rendering session bound to a single [SurfaceView] composition lifecycle.
 *
 * Destroys engine, scene, renderer, swapChain, lights, duplicated material instances, and asset
 * deterministically on [destroy] (called when leaving RESUMED / composition disposal).
 */
internal class FilamentMuscleSession(
    private val viewportView: android.view.View,
    initialState: Muscle3dViewportState,
    initialDirectBuffer: ByteBuffer?,
    initialNativeBaseColors: Map<Long, Int>? = null,
    private val onMeshPicked: (Int) -> Unit,
    private val onFrameTimeAverageUpdated: (Double) -> Unit,
    private val onGestureDebugUpdated: (Muscle3dGestureDebugState) -> Unit,
    private val onRendererReady: (Long, Long) -> Unit,
    private val onRendererError: () -> Unit
) {
    private val screenName: String = initialState.screenName
    private val viewTypeLabel: String = if (viewportView is TextureView) "TextureView" else "SurfaceView"
    private val choreographer: Choreographer = Choreographer.getInstance()
    private val frameTimeWindow = FrameTimeWindow(windowSize = 120)

    private var retainedBundle: Muscle3dEngineHolder.RetainedBundle? = null
    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var cameraEntity: Int = 0
    private var keyLightEntity: Int = 0
    private var indirectLight: IndirectLight? = null
    private var swapChain: SwapChain? = null
    private var displayHelper: DisplayHelper? = null
    private var uiHelper: UiHelper? = null

    private var materialProvider: MaterialProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var filamentAsset: FilamentAsset? = null

    private val coordinatorHandle = Managed3dSession { destroy() }

    private var currentState: Muscle3dViewportState = initialState
    private var loadedAssetKey: String? = null
    private var lastResetCameraTrigger: Int = initialState.resetCameraTrigger
    private var destroyed: Boolean = false
    private var swapChainDestroyMsInDestroy: Long = 0L
    private var lastFrameNanos: Long = 0L
    private var framesSinceUiPublish: Int = 0
    private val sessionCreationTimeMs = SystemClock.elapsedRealtime()
    private val entryStartTimeMs: Long =
        Muscle3dEngineHolder.consumeScreenEntryTimeMs(initialState.screenName) ?: sessionCreationTimeMs
    private var firstFrameLogged = false

    // Camera spherical orbit & pan state around normalized unit-cube model
    private var yawRad: Double = initialState.initialYawRad
    private var pitchRad: Double = DEFAULT_PITCH_RAD
    private var distance: Double = DEFAULT_DISTANCE
    private var cameraTarget: CameraTarget = Muscle3dPanMath.reset()
    private var modelPanHalfExtents: PanHalfExtents = PanHalfExtents()

    // Two-finger pan midpoint tracking (runs simultaneously with pinch zoom)
    private var isTwoFingerPanning: Boolean = false
    private var lastTwoFingerFocusX: Float = 0f
    private var lastTwoFingerFocusY: Float = 0f

    // Read-only gesture debug telemetry
    private val gestureDebugThrottle = Muscle3dGestureDebugThrottle(
        minIntervalMs = Muscle3dGestureDebugThrottle.DEFAULT_MIN_INTERVAL_MS,
        clockMs = { SystemClock.elapsedRealtime() }
    )
    private var touchDownCount: Int = 0
    private var touchMoveCount: Int = 0
    private var touchUpCount: Int = 0
    private var lastPointerCount: Int = 0
    private var resetCount: Int = 0
    private var mappedEntityCount: Int = 0
    private var totalMeshCount: Int = initialState.meshes.size

    // Entity <-> glTF nodeIndex mapping
    private val nodeIndexToEntity = LinkedHashMap<Int, Int>()
    private val entityToNodeIndex = LinkedHashMap<Int, Int>()

    private val resetController = Muscle3dSessionResetController<MaterialInstance>()
    private var loggedEditorialMaterialForSession: Boolean = false

    private val backendOps = object : Muscle3dBackendOps<MaterialInstance> {
        override fun getPrimitiveCount(entity: Int): Int {
            val eng = engine ?: return 0
            val ri = eng.renderableManager.getInstance(entity)
            return if (ri == 0) 0 else eng.renderableManager.getPrimitiveCount(ri)
        }

        override fun getMaterialInstanceAt(entity: Int, primitiveIndex: Int): MaterialInstance? {
            val eng = engine ?: return null
            val ri = eng.renderableManager.getInstance(entity)
            return if (ri == 0) null else eng.renderableManager.getMaterialInstanceAt(ri, primitiveIndex)
        }

        override fun setMaterialInstanceAt(entity: Int, primitiveIndex: Int, material: MaterialInstance) {
            val eng = engine ?: return
            val ri = eng.renderableManager.getInstance(entity)
            if (ri != 0) {
                eng.renderableManager.setMaterialInstanceAt(ri, primitiveIndex, material)
            }
        }

        override fun duplicateAndTintHighlight(
            original: MaterialInstance,
            name: String,
            highlightColorArgb: Int
        ): MaterialInstance {
            val copy = MaterialInstance.duplicate(original, name)
            val pal = currentState.effectivePalette()
            val isEd = pal?.isEditorial == true
            val emissiveScale = if (isEd) {
                com.example.ui.theme.Editorial3dPaletteConstants.SELECTED_EMISSIVE_SCALE
            } else {
                0.25f
            }
            FilamentEditorialStyleHelper.applyMaterialParameters(
                instance = copy,
                argb = highlightColorArgb,
                emissiveScale = emissiveScale,
                roughnessFactor = if (isEd) pal?.highlightRoughnessFactor else null,
                metallicFactor = if (isEd) pal?.highlightMetallicFactor else null,
                tag = TAG
            )
            return copy
        }

        override fun createRegionStyleInstance(
            template: MaterialInstance,
            style: Muscle3dMeshStyle
        ): MaterialInstance = MaterialInstance.duplicate(
            template,
            "muscle3d_region_${style.name.lowercase()}"
        )

        override fun updateRegionStyleInstance(
            instance: MaterialInstance,
            style: Muscle3dMeshStyle,
            palette: Any
        ) {
            FilamentEditorialStyleHelper.applyStyleMaterial(
                instance = instance,
                style = style,
                palette = palette as Muscle3dStylePalette,
                tag = TAG
            )
        }

        override fun createEditorialNeutralInstance(
            template: MaterialInstance,
            name: String
        ): MaterialInstance = MaterialInstance.duplicate(template, name)

        override fun updateEditorialNeutralInstance(
            instance: MaterialInstance,
            clampedColorArgb: Int,
            palette: Any
        ) {
            val p = palette as Muscle3dStylePalette
            FilamentEditorialStyleHelper.applyMaterialParameters(
                instance = instance,
                argb = clampedColorArgb,
                emissiveScale = p.neutralEmissiveScale,
                roughnessFactor = p.neutralRoughnessFactor,
                metallicFactor = p.neutralMetallicFactor,
                tag = TAG
            )
        }

        override fun onEditorialNeutralSetup(
            templateCount: Int,
            mode: String,
            neutralInstances: List<MaterialInstance>
        ) {
            if (!loggedEditorialMaterialForSession) {
                loggedEditorialMaterialForSession = true
                FilamentEditorialStyleHelper.emitEditorialMaterialLog(templateCount, mode, neutralInstances)
            }
        }

        override fun getNativeBaseColorArgb(entity: Int, primitiveIndex: Int): Int? {
            val nodeIdx = entityToNodeIndex[entity] ?: return null
            return retainedBundle?.nativeBaseColorsByNodePrim?.get(
                com.example.muscle3d.domain.GlbMaterialColorReader.packKey(nodeIdx, primitiveIndex)
            )
        }

        override fun destroyMaterialInstance(material: MaterialInstance) {
            engine?.destroyMaterialInstance(material)
        }

        override fun addEntityToScene(entity: Int) {
            scene?.addEntity(entity)
        }

        override fun removeEntityFromScene(entity: Int) {
            scene?.removeEntity(entity)
        }
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (destroyed) return
            choreographer.postFrameCallback(this)

            if (lastFrameNanos != 0L) {
                val frameMs = (frameTimeNanos - lastFrameNanos) / 1_000_000.0
                val avg = frameTimeWindow.recordFrameMs(frameMs)
                framesSinceUiPublish++
                if (avg != null && (framesSinceUiPublish >= FRAME_PUBLISH_STRIDE || framesSinceUiPublish == 1)) {
                    framesSinceUiPublish = 0
                    onFrameTimeAverageUpdated(avg)
                }
            }
            lastFrameNanos = frameTimeNanos

            val activeRenderer = renderer ?: return
            val activeSwapChain = swapChain ?: return
            val activeView = view ?: return

            val isFirstFrame = !firstFrameLogged
            if (isFirstFrame) {
                Trace.beginSection("tab_entry_to_3d_first_frame")
            }
            val rendered = try {
                if (activeRenderer.beginFrame(activeSwapChain, frameTimeNanos)) {
                    activeRenderer.render(activeView)
                    activeRenderer.endFrame()
                    true
                } else {
                    false
                }
            } finally {
                if (isFirstFrame) {
                    Trace.endSection()
                }
            }
            if (isFirstFrame && rendered) {
                firstFrameLogged = true
                val firstFrameMs = (SystemClock.elapsedRealtime() - entryStartTimeMs).coerceAtLeast(0L)
                Log.i(
                    Muscle3dEngineHolder.PERF_TAG,
                    "Muscle3dPerf event=tab_entry_to_3d_first_frame ms=$firstFrameMs screen=$screenName view=$viewTypeLabel"
                )
            }
        }
    }

    init {
        val initT0 = SystemClock.elapsedRealtime()
        Trace.beginSection("Muscle3d:session_init")
        try {
            // Condition 5: destroy any stale session first, never throw
            Muscle3dSessionCoordinator.shared.activate(coordinatorHandle)
            acquireHeldEngineAndScene()
            setupSurfaceCallbacks()
            setupTouchGestures()
            val loadedOk = attachOrLoadAsset(initialState, initialDirectBuffer, initialNativeBaseColors)
            applyBackgroundColor(initialState.backgroundColorArgb)
            applyEffectiveLighting(initialState)
            if (loadedOk) {
                applyVisibility(initialState.visibleNodeIndices)
                applyRenderMode(initialState)
            }
            updateCameraLookAt()
            publishGestureDebug(Muscle3dGesturePublishReason.INIT)
            choreographer.postFrameCallback(frameCallback)
        } finally {
            Trace.endSection()
        }
        val sessionInitMs = (SystemClock.elapsedRealtime() - initT0).coerceAtLeast(0L)
        val fromSuffix = Muscle3dEngineHolder.perfFromSuffix()
        Log.i(
            Muscle3dEngineHolder.PERF_TAG,
            "Muscle3dPerf event=session_init ms=$sessionInitMs screen=$screenName view=$viewTypeLabel$fromSuffix"
        )
    }

    fun needsAssetReload(state: Muscle3dViewportState): Boolean {
        return !destroyed && assetKeyFor(state) != loadedAssetKey
    }

    fun applyState(state: Muscle3dViewportState, reloadDirectBuffer: ByteBuffer? = null, reloadNativeBaseColors: Map<Long, Int>? = null) {
        if (destroyed) return
        val previous = currentState
        currentState = state

        val desiredAssetKey = assetKeyFor(state)
        val reloadedAsset = desiredAssetKey != loadedAssetKey && reloadDirectBuffer != null
        if (reloadedAsset) {
            val loadedOk = loadAssetFromBuffer(state, reloadDirectBuffer!!, reloadNativeBaseColors)
            if (!loadedOk) {
                publishGestureDebug(Muscle3dGesturePublishReason.ASSET_LOAD)
                return
            }
            publishGestureDebug(Muscle3dGesturePublishReason.ASSET_LOAD)
        }
        if (state.backgroundColorArgb != previous.backgroundColorArgb) {
            applyBackgroundColor(state.backgroundColorArgb)
        }
        if (state.effectivePalette() != previous.effectivePalette()) {
            applyEffectiveLighting(state)
        }
        if (reloadedAsset || state.visibleNodeIndices != previous.visibleNodeIndices) {
            applyVisibility(state.visibleNodeIndices)
        }
        if (reloadedAsset ||
            state.renderMode != previous.renderMode ||
            state.selectedNodeIndex != previous.selectedNodeIndex ||
            state.highlightColorArgb != previous.highlightColorArgb ||
            state.effectivePalette() != previous.effectivePalette()
        ) {
            applyRenderMode(state)
        }
        if (state.initialYawRad != previous.initialYawRad) {
            yawRad = state.initialYawRad
            pitchRad = DEFAULT_PITCH_RAD
            distance = DEFAULT_DISTANCE
            cameraTarget = Muscle3dPanMath.reset()
            updateCameraLookAt()
            publishGestureDebug(Muscle3dGesturePublishReason.CAMERA_RESET)
        }
        if (state.resetCameraTrigger != lastResetCameraTrigger) {
            lastResetCameraTrigger = state.resetCameraTrigger
            resetCamera()
        }
    }

    private fun applyEffectiveLighting(state: Muscle3dViewportState) {
        val pal = state.effectivePalette()
        val isEditorial = pal?.isEditorial == true
        val isDark = pal?.isDark ?: (state.backgroundColorArgb == com.example.ui.theme.Editorial3dPaletteConstants.DARK_BACKGROUND_ARGB)
        retainedBundle?.let { bundle ->
            bundle.appliedLightingMode = FilamentEditorialStyleHelper.applyStudioLightingIfChanged(
                engine = engine,
                keyLightEntity = keyLightEntity,
                indirectLight = indirectLight,
                previousMode = bundle.appliedLightingMode,
                isEditorial = isEditorial,
                isDark = isDark
            )
        }
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        val totalT0 = SystemClock.elapsedRealtime()
        swapChainDestroyMsInDestroy = 0L
        Trace.beginSection("Muscle3d:destroy_session")
        try {
            Muscle3dSessionCoordinator.shared.deactivate(coordinatorHandle)
            choreographer.removeFrameCallback(frameCallback)
            viewportView.setOnTouchListener(null)

            val eng = engine
            if (eng != null) {
                // C2/C3: reset highlight/region material overrides and remove asset entities from scene,
                // while keeping Engine, Loaders, Renderer, Scene, View, Camera, and FilamentAsset in holder.
                resetController.resetForSessionExit(backendOps)
                nodeIndexToEntity.clear()
                entityToNodeIndex.clear()

                // Accepted on TextureView: UiHelper.detach() clears the SurfaceTextureListener so
                // onSurfaceTextureDestroyed does not eagerly release UiHelper's Surface wrapper (released by GC).
                // The explicit destroySwapChain + flushAndWait below ensures no GPU resource leaks.
                uiHelper?.detach()
                uiHelper = null
                displayHelper?.detach()
                displayHelper = null

                swapChain?.let {
                    val swapT0 = SystemClock.elapsedRealtime()
                    Trace.beginSection("Muscle3d:destroy_swapchain")
                    try {
                        eng.destroySwapChain(it)
                        eng.flushAndWait()
                    } finally {
                        Trace.endSection()
                    }
                    val swapMs = (SystemClock.elapsedRealtime() - swapT0).coerceAtLeast(0L)
                    swapChainDestroyMsInDestroy += swapMs
                    Log.i(Muscle3dEngineHolder.PERF_TAG, "Muscle3dPerf event=destroy_swapchain ms=$swapMs screen=$screenName")
                }
                swapChain = null
            }

            engine = null
            renderer = null
            scene = null
            view = null
            camera = null
            cameraEntity = 0
            keyLightEntity = 0
            indirectLight = null
            materialProvider = null
            assetLoader = null
            resourceLoader = null
            filamentAsset = null
            loadedAssetKey = null
            retainedBundle = null
        } finally {
            Trace.endSection()
        }

        val totalMs = (SystemClock.elapsedRealtime() - totalT0).coerceAtLeast(0L)
        val restMs = (totalMs - swapChainDestroyMsInDestroy).coerceAtLeast(0L)
        Log.i(Muscle3dEngineHolder.PERF_TAG, "Muscle3dPerf event=destroy_rest ms=$restMs screen=$screenName")
    }

    private fun acquireHeldEngineAndScene() {
        val bundle = Muscle3dEngineHolder.acquireOrCreate(screenName)
        retainedBundle = bundle
        engine = bundle.engine
        renderer = bundle.renderer
        scene = bundle.scene
        view = bundle.view
        camera = bundle.camera
        cameraEntity = bundle.cameraEntity
        keyLightEntity = bundle.keyLightEntity
        indirectLight = bundle.indirectLight
        materialProvider = bundle.materialProvider
        assetLoader = bundle.assetLoader
        resourceLoader = bundle.resourceLoader
    }

    private fun setupSurfaceCallbacks() {
        val helperDisplay = DisplayHelper(viewportView.context)
        displayHelper = helperDisplay

        val helperUi = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
        helperUi.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                if (destroyed) return
                val eng = engine ?: return
                swapChain?.let { old ->
                    eng.destroySwapChain(old)
                    if (viewportView is TextureView) {
                        eng.flushAndWait()
                    }
                }
                swapChain = eng.createSwapChain(surface)
                viewportView.display?.let { helperDisplay.attach(renderer!!, it) }
                val w = viewportView.width
                val h = viewportView.height
                if (w > 0 && h > 0) {
                    view?.viewport = Viewport(0, 0, w, h)
                    camera?.setProjection(45.0, w.toDouble() / h.toDouble(), 0.1, 100.0, Camera.Fov.VERTICAL)
                }
            }

            override fun onDetachedFromSurface() {
                helperDisplay.detach()
                val eng = engine ?: return
                swapChain?.let {
                    val swapT0 = SystemClock.elapsedRealtime()
                    Trace.beginSection("Muscle3d:destroy_swapchain")
                    try {
                        eng.destroySwapChain(it)
                        eng.flushAndWait()
                    } finally {
                        Trace.endSection()
                    }
                    val swapMs = (SystemClock.elapsedRealtime() - swapT0).coerceAtLeast(0L)
                    if (destroyed) {
                        swapChainDestroyMsInDestroy += swapMs
                    }
                    Log.i(Muscle3dEngineHolder.PERF_TAG, "Muscle3dPerf event=destroy_swapchain ms=$swapMs screen=$screenName")
                }
                swapChain = null
            }

            override fun onResized(width: Int, height: Int) {
                if (destroyed || width <= 0 || height <= 0) return
                view?.viewport = Viewport(0, 0, width, height)
                val aspect = width.toDouble() / height.toDouble()
                camera?.setProjection(45.0, aspect, 0.1, 100.0, Camera.Fov.VERTICAL)
            }
        }
        when (viewportView) {
            is SurfaceView -> helperUi.attachTo(viewportView)
            is TextureView -> helperUi.attachTo(viewportView)
            else -> error("Unsupported 3D viewport view: ${viewportView::class.java.name}")
        }
        uiHelper = helperUi
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTouchGestures() {
        val scaleDetector = ScaleGestureDetector(
            viewportView.context,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    val factor = detector.scaleFactor
                    if (factor.isFinite() && factor > 0f) {
                        distance = (distance / factor.toDouble()).coerceIn(MIN_DISTANCE, MAX_DISTANCE)
                        updateCameraLookAt()
                    }
                    return true
                }
            }
        )

        val gestureDetector = GestureDetector(
            viewportView.context,
            object : GestureDetector.SimpleOnGestureListener() {
                override fun onDown(e: MotionEvent): Boolean = true

                override fun onScroll(
                    e1: MotionEvent?,
                    e2: MotionEvent,
                    distanceX: Float,
                    distanceY: Float
                ): Boolean {
                    if (e2.pointerCount == 1 && !scaleDetector.isInProgress) {
                        yawRad -= distanceX.toDouble() * ORBIT_SENSITIVITY_RAD_PER_PX
                        pitchRad = (pitchRad + distanceY.toDouble() * ORBIT_SENSITIVITY_RAD_PER_PX)
                            .coerceIn(MIN_PITCH_RAD, MAX_PITCH_RAD)
                        updateCameraLookAt()
                        return true
                    }
                    return false
                }

                override fun onDoubleTap(e: MotionEvent): Boolean {
                    resetCamera()
                    return true
                }

                override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                    performPick(e.x.toInt(), e.y.toInt())
                    return true
                }
            }
        )

        viewportView.setOnTouchListener { view, event ->
            if (destroyed) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.parent?.requestDisallowInterceptTouchEvent(false)
            }
            lastPointerCount = event.pointerCount
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> touchDownCount++
                MotionEvent.ACTION_MOVE -> touchMoveCount++
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> touchUpCount++
            }
            handleTwoFingerPan(event)
            scaleDetector.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            val publishReason = when (event.actionMasked) {
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> Muscle3dGesturePublishReason.TOUCH_END
                else -> Muscle3dGesturePublishReason.TOUCH_STREAM
            }
            publishGestureDebug(publishReason)
            true
        }
    }

    private fun handleTwoFingerPan(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isTwoFingerPanning = false
                return
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (event.pointerCount <= 2) {
                    isTwoFingerPanning = false
                    return
                }
            }
        }

        if (event.pointerCount != 2) {
            isTwoFingerPanning = false
            return
        }

        val focusX = (event.getX(0) + event.getX(1)) * 0.5f
        val focusY = (event.getY(0) + event.getY(1)) * 0.5f

        if (!isTwoFingerPanning || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            isTwoFingerPanning = true
            lastTwoFingerFocusX = focusX
            lastTwoFingerFocusY = focusY
            return
        }

        if (event.actionMasked == MotionEvent.ACTION_MOVE) {
            val dx = (focusX - lastTwoFingerFocusX).toDouble()
            val dy = (focusY - lastTwoFingerFocusY).toDouble()
            lastTwoFingerFocusX = focusX
            lastTwoFingerFocusY = focusY
            if (dx != 0.0 || dy != 0.0) {
                cameraTarget = Muscle3dPanMath.applyScreenPan(
                    currentTarget = cameraTarget,
                    deltaScreenX = dx,
                    deltaScreenY = dy,
                    yawRad = yawRad,
                    pitchRad = pitchRad,
                    cameraDistance = distance,
                    viewportHeightPx = viewportView.height.toDouble(),
                    modelHalfExtents = modelPanHalfExtents
                )
                updateCameraLookAt()
            }
        }
    }

    private fun performPick(touchX: Int, touchY: Int) {
        val activeView = view ?: return
        val height = viewportView.height
        val width = viewportView.width
        if (width <= 0 || height <= 0) return

        val filamentX = touchX.coerceIn(0, width - 1)
        val filamentY = (height - 1 - touchY).coerceIn(0, height - 1)
        val handler = viewportView.handler ?: return

        activeView.pick(filamentX, filamentY, handler) { result ->
            if (destroyed) return@pick
            val pickedEntity = result.renderable
            if (pickedEntity != 0) {
                val nodeIndex = entityToNodeIndex[pickedEntity]
                if (nodeIndex != null) {
                    onMeshPicked(nodeIndex)
                }
            }
        }
    }

    private fun assetKeyFor(state: Muscle3dViewportState): String {
        val payload = state.glbPayload
        return if (payload != null) "payload:${payload.loadId}" else "asset:${state.glbAssetPath}"
    }

    private fun attachOrLoadAsset(
        state: Muscle3dViewportState,
        directBuffer: ByteBuffer?,
        nativeBaseColors: Map<Long, Int>?
    ): Boolean {
        val eng = engine ?: return false
        val bundle = retainedBundle ?: return false
        val desiredKey = assetKeyFor(state)
        val existingAsset = bundle.filamentAsset
        if (existingAsset != null && bundle.loadedAssetKey == desiredKey) {
            val warmT0 = SystemClock.elapsedRealtime()
            Trace.beginSection("Muscle3d:warm_attach")
            val mappedOk = try {
                filamentAsset = existingAsset
                loadedAssetKey = desiredKey
                modelPanHalfExtents = bundle.modelPanHalfExtents
                cameraTarget = Muscle3dPanMath.clampTarget(cameraTarget, modelPanHalfExtents)
                buildEntityNodeMapping(eng, existingAsset, state.meshes)
            } finally {
                Trace.endSection()
            }
            if (!mappedOk) return false
            val warmMs = (SystemClock.elapsedRealtime() - warmT0).coerceAtLeast(0L)
            Log.i(Muscle3dEngineHolder.PERF_TAG, "Muscle3dPerf event=warm_attach ms=$warmMs screen=$screenName")
            val postMem = AndroidMemorySnapshotProvider.currentAllocatedBytes()
            onRendererReady(0L, postMem)
            return true
        }
        val buf = directBuffer ?: return false
        return loadAssetFromBuffer(state, buf, nativeBaseColors)
    }

    private fun loadAssetFromBuffer(
        state: Muscle3dViewportState,
        directBuffer: ByteBuffer,
        nativeBaseColors: Map<Long, Int>?
    ): Boolean {
        val eng = engine ?: return false
        val loader = assetLoader ?: return false
        val resLoader = resourceLoader ?: return false

        resetController.resetForSessionExit(backendOps)
        destroyLoadedAsset()

        val gpuStartMs = SystemClock.elapsedRealtime()
        Trace.beginSection("Muscle3d:asset_load")
        val asset = try {
            directBuffer.rewind()
            val createdAsset = loader.createAsset(directBuffer)
            if (createdAsset == null) {
                onRendererError()
                return false
            }
            resLoader.loadResources(createdAsset)
            createdAsset.releaseSourceData()
            createdAsset
        } finally {
            Trace.endSection()
        }
        val assetLoadMs = (SystemClock.elapsedRealtime() - gpuStartMs).coerceAtLeast(0L)
        Log.i(Muscle3dEngineHolder.PERF_TAG, "Muscle3dPerf event=asset_load ms=$assetLoadMs screen=$screenName")

        filamentAsset = asset
        val key = assetKeyFor(state)
        loadedAssetKey = key

        centerAndFitModelToUnitCube(eng, asset)
        retainedBundle?.let { bundle ->
            bundle.filamentAsset = asset
            bundle.loadedAssetKey = key
            bundle.modelPanHalfExtents = modelPanHalfExtents
            bundle.nativeBaseColorsByNodePrim = nativeBaseColors
        }
        loggedEditorialMaterialForSession = false
        val mappedOk = buildEntityNodeMapping(eng, asset, state.meshes)
        if (!mappedOk) {
            return false
        }

        val gpuElapsedMs = (SystemClock.elapsedRealtime() - gpuStartMs).coerceAtLeast(0L)
        val postLoadMem = AndroidMemorySnapshotProvider.currentAllocatedBytes()
        onRendererReady(gpuElapsedMs, postLoadMem)
        return true
    }

    private fun centerAndFitModelToUnitCube(eng: Engine, asset: FilamentAsset) {
        val tm = eng.transformManager
        val rootInstance = tm.getInstance(asset.root)
        if (rootInstance == 0) return

        val box = asset.boundingBox
        val center = box.center
        val halfExtent = box.halfExtent
        val maxHalfExtent = max(halfExtent[0], max(halfExtent[1], halfExtent[2]))
        val scale = if (maxHalfExtent > 1e-6f) 1.0f / maxHalfExtent else 1.0f

        // Column-major 4x4 affine matrix: scale then translate(-center * scale)
        val matrix = floatArrayOf(
            scale, 0f, 0f, 0f,
            0f, scale, 0f, 0f,
            0f, 0f, scale, 0f,
            -center[0] * scale, -center[1] * scale, -center[2] * scale, 1f
        )
        tm.setTransform(rootInstance, matrix)

        val scaledHalfX = (halfExtent[0] * scale).toDouble().let { if (it.isFinite() && it > 1e-6) it else 1.0 }
        val scaledHalfY = (halfExtent[1] * scale).toDouble().let { if (it.isFinite() && it > 1e-6) it else 1.0 }
        val scaledHalfZ = (halfExtent[2] * scale).toDouble().let { if (it.isFinite() && it > 1e-6) it else 1.0 }
        modelPanHalfExtents = PanHalfExtents(scaledHalfX, scaledHalfY, scaledHalfZ)
        cameraTarget = Muscle3dPanMath.clampTarget(cameraTarget, modelPanHalfExtents)
    }

    private fun buildEntityNodeMapping(
        eng: Engine,
        asset: FilamentAsset,
        parsedMeshes: List<GlbMeshNode>
    ): Boolean {
        nodeIndexToEntity.clear()
        entityToNodeIndex.clear()
        resetController.attachedEntities.clear()

        val namedEntities = asset.renderableEntities.map { entity ->
            entity to asset.getName(entity)
        }
        return when (val result = Muscle3dEntityNodeMapper.mapByExactName(namedEntities, parsedMeshes)) {
            is Muscle3dEntityMappingResult.Success -> {
                nodeIndexToEntity.putAll(result.nodeIndexToEntity)
                entityToNodeIndex.putAll(result.entityToNodeIndex)
                mappedEntityCount = result.diagnostics.matchedCount
                totalMeshCount = result.diagnostics.meshCount
                publishGestureDebug(Muscle3dGesturePublishReason.MAPPED_COUNT_UPDATE)
                true
            }
            is Muscle3dEntityMappingResult.Failure -> {
                val diag = result.diagnostics
                mappedEntityCount = diag.matchedCount
                totalMeshCount = diag.meshCount
                publishGestureDebug(Muscle3dGesturePublishReason.MAPPED_COUNT_UPDATE)
                Log.w(
                    TAG,
                    "Exact entity-to-mesh mapping failed (${result.reason}): " +
                        "entities=${diag.entityCount}, meshes=${diag.meshCount}, " +
                        "matched=${diag.matchedCount}, nameless=${diag.namelessEntityCount}, " +
                        "firstUnmatched=${diag.firstUnmatchedMeshName ?: "<none>"}"
                )
                destroyLoadedAsset()
                onRendererError()
                false
            }
        }
    }

    private fun applyVisibility(visibleNodeIndices: Set<Int>) {
        if (scene == null) return
        resetController.applyVisibility(
            visibleNodeIndices = visibleNodeIndices,
            nodeIndexToEntity = nodeIndexToEntity,
            ops = backendOps
        )
    }

    private fun applyHighlight(selectedNodeIndex: Int?, highlightColorArgb: Int) {
        if (engine == null) return
        val targetEntity = selectedNodeIndex?.let { nodeIndexToEntity[it] }
        resetController.applyHighlight(
            targetEntity = targetEntity,
            highlightColorArgb = highlightColorArgb,
            ops = backendOps
        )
    }

    private fun applyRenderMode(state: Muscle3dViewportState) {
        if (engine == null) return
        val pal = state.effectivePalette()
        val useEditorial = pal?.isEditorial == true
        val clayArgb = pal?.neutralArgb
        val roleArgbs = if (pal != null && useEditorial) com.example.ui.theme.highlightedRoleArgbsForContrastGuard(pal) else emptyList()
        val clampTone: (Int, Int?, List<Int>) -> Int = { clay, native, roles ->
            com.example.ui.theme.clampEditorialTemplateClayTone(clay, native, roles)
        }
        when (val mode = state.renderMode) {
            is Muscle3dRenderMode.LabHighlight -> {
                if (resetController.sharedStyleInstances.isNotEmpty() ||
                    resetController.savedRegionOriginalsByEntity.isNotEmpty()
                ) {
                    resetController.restoreRegionStylesAndDestroyShared(backendOps)
                }
                resetController.applyLabHighlight(
                    nodeIndexToEntity = nodeIndexToEntity,
                    targetEntity = state.selectedNodeIndex?.let { nodeIndexToEntity[it] },
                    highlightColorArgb = state.highlightColorArgb,
                    ops = backendOps,
                    useEditorialClay = useEditorial,
                    clayArgb = clayArgb,
                    highlightedRoleArgbs = roleArgbs,
                    palette = pal,
                    clampTone = clampTone
                )
            }
            is Muscle3dRenderMode.RegionStyled -> {
                if (resetController.highlightedEntity != null ||
                    resetController.ownedHighlightInstances.isNotEmpty()
                ) {
                    resetController.restoreHighlightAndDestroyCopies(backendOps)
                }
                resetController.applyRegionStyles(
                    nodeIndexToEntity = nodeIndexToEntity,
                    nodeStyles = mode.nodeStyles,
                    palette = mode.palette,
                    tintedStyles = TINTED_REGION_STYLES,
                    ops = backendOps,
                    useEditorialClay = useEditorial,
                    clayArgb = clayArgb,
                    highlightedRoleArgbs = roleArgbs,
                    clampTone = clampTone
                )
            }
        }
    }

    private fun destroyLoadedAsset() {
        resetController.detachAllEntitiesFromScene(backendOps)
        nodeIndexToEntity.clear()
        entityToNodeIndex.clear()
        retainedBundle?.let { Muscle3dEngineHolder.destroyHeldAsset(it) }
        filamentAsset = null
        loadedAssetKey = null
    }

    private fun applyBackgroundColor(argb: Int) {
        val activeRenderer = renderer ?: return
        val (r, g, b) = argbToLinearRgb(argb)
        val options = Renderer.ClearOptions().apply {
            clear = true
            discard = true
            clearColor = floatArrayOf(r, g, b, 1.0f)
        }
        activeRenderer.clearOptions = options
    }

    private fun resetCamera() {
        yawRad = currentState.initialYawRad
        pitchRad = DEFAULT_PITCH_RAD
        distance = DEFAULT_DISTANCE
        cameraTarget = Muscle3dPanMath.reset()
        resetCount++
        updateCameraLookAt()
        publishGestureDebug(Muscle3dGesturePublishReason.CAMERA_RESET)
    }

    private fun updateCameraLookAt() {
        val cam = camera ?: return
        val cosPitch = cos(pitchRad)
        val eyeX = cameraTarget.x + distance * cosPitch * sin(yawRad)
        val eyeY = cameraTarget.y + distance * sin(pitchRad)
        val eyeZ = cameraTarget.z + distance * cosPitch * cos(yawRad)
        cam.lookAt(
            eyeX, eyeY, eyeZ,
            cameraTarget.x, cameraTarget.y, cameraTarget.z,
            0.0, 1.0, 0.0
        )
    }

    private fun publishGestureDebug(reason: Muscle3dGesturePublishReason) {
        if (destroyed) return
        val isLabHighlightMode = currentState.renderMode is Muscle3dRenderMode.LabHighlight
        if (!gestureDebugThrottle.shouldPublish(isLabHighlightMode = isLabHighlightMode, reason = reason)) {
            return
        }
        onGestureDebugUpdated(
            Muscle3dGestureDebugState(
                downCount = touchDownCount,
                moveCount = touchMoveCount,
                upCount = touchUpCount,
                lastPointerCount = lastPointerCount,
                yawDeg = Math.toDegrees(yawRad),
                pitchDeg = Math.toDegrees(pitchRad),
                distance = distance,
                panX = cameraTarget.x,
                panY = cameraTarget.y,
                resetCount = resetCount,
                mappedEntityCount = mappedEntityCount,
                totalMeshCount = totalMeshCount
            )
        )
    }

    companion object {
        private const val TAG = "FilamentMuscleRenderer"
        private val TINTED_REGION_STYLES = listOf(
            Muscle3dMeshStyle.STABILISER,
            Muscle3dMeshStyle.SECONDARY,
            Muscle3dMeshStyle.PRIMARY,
            Muscle3dMeshStyle.STRETCHED,
            Muscle3dMeshStyle.SELECTED,
            Muscle3dMeshStyle.VOLUME_BAND_1,
            Muscle3dMeshStyle.VOLUME_BAND_2,
            Muscle3dMeshStyle.VOLUME_BAND_3,
            Muscle3dMeshStyle.VOLUME_BAND_4,
            Muscle3dMeshStyle.VOLUME_BAND_1_SELECTED,
            Muscle3dMeshStyle.VOLUME_BAND_2_SELECTED,
            Muscle3dMeshStyle.VOLUME_BAND_3_SELECTED,
            Muscle3dMeshStyle.VOLUME_BAND_4_SELECTED
        )
        private const val DEFAULT_YAW_RAD = 0.0
        private const val DEFAULT_PITCH_RAD = 0.12
        private const val DEFAULT_DISTANCE = 2.7
        private const val MIN_DISTANCE = 1.15
        private const val MAX_DISTANCE = 6.5
        private const val MIN_PITCH_RAD = -1.43 // ~ -82 deg
        private const val MAX_PITCH_RAD = 1.43  // ~ +82 deg
        private const val ORBIT_SENSITIVITY_RAD_PER_PX = 0.0085
        private const val FRAME_PUBLISH_STRIDE = 15

        private fun argbToLinearRgb(argb: Int): Triple<Float, Float, Float> {
            val sr = Color.red(argb) / 255.0f
            val sg = Color.green(argb) / 255.0f
            val sb = Color.blue(argb) / 255.0f
            return Triple(srgbToLinear(sr), srgbToLinear(sg), srgbToLinear(sb))
        }

        private fun srgbToLinear(c: Float): Float {
            return if (c <= 0.04045f) {
                c / 12.92f
            } else {
                ((c + 0.055f) / 1.055f).toDouble().pow(2.4).toFloat()
            }
        }
    }
}
