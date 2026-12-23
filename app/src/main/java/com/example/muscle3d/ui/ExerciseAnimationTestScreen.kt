package com.example.muscle3d.ui

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.Choreographer
import android.view.SurfaceView
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.*
import com.google.android.filament.IndirectLight
import com.google.android.filament.Renderer
import com.google.android.filament.utils.ModelViewer
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer

private const val TEST_GLB_ASSET_PATH = "models/exercise_anim_test_v4.glb"
private const val MESH_MAP_ASSET_PATH = "models/muscle3d_mesh_map.json"
private const val INDIRECT_LIGHT_INTENSITY = 30_000f

private data class LoadedModelAssets(val glbBuffer: ByteBuffer, val meshNames: List<String>)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("ClickableViewAccessibility")
@Composable
fun ExerciseAnimationTestScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboardManager = LocalClipboardManager.current

    val (surfaceView, modelViewer) = remember {
        Utils.init()
        val sv = SurfaceView(context)
        val mv = ModelViewer(sv)
        mv.scene.indirectLight = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(1f, 1f, 1f))
            .intensity(INDIRECT_LIGHT_INTENSITY)
            .build(mv.engine)
        mv.renderer.clearOptions = Renderer.ClearOptions().apply {
            clear = true
            clearColor = floatArrayOf(0.5f, 0.5f, 0.5f, 1f)
        }
        sv.setOnTouchListener(mv)
        sv to mv
    }

    var isLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var animationNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedAnimIndex by remember { mutableIntStateOf(0) }
    var selectedDurationSec by remember { mutableFloatStateOf(0f) }
    var matchedMeshCount by remember { mutableIntStateOf(0) }
    var totalMeshCount by remember { mutableIntStateOf(0) }
    var loadTimeMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(true) }
    var speedMultiplier by remember { mutableFloatStateOf(1f) }
    var frameStats by remember { mutableStateOf(FrameIntervalStats()) }

    val animTimeRef = remember { floatArrayOf(0f) }
    val tracker = remember { FrameIntervalTracker(maxSamples = 120) }
    val latestPlaying by rememberUpdatedState(isPlaying)
    val latestSpeed by rememberUpdatedState(speedMultiplier)
    val latestSelected by rememberUpdatedState(selectedAnimIndex)
    val latestLoaded by rememberUpdatedState(!isLoading && !loadFailed)

    LaunchedEffect(modelViewer) {
        val t0 = SystemClock.elapsedRealtime()
        try {
            val loaded = withContext(Dispatchers.IO) {
                val bytes = context.assets.open(TEST_GLB_ASSET_PATH).use { it.readBytes() }
                val direct = ByteBuffer.allocateDirect(bytes.size).apply { put(bytes); rewind() }
                val meshNames = try {
                    val json = context.assets.open(MESH_MAP_ASSET_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    collectMeshNamesFromRegionsJson(json)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    emptyList()
                }
                LoadedModelAssets(direct, meshNames)
            }
            coroutineContext.ensureActive()
            modelViewer.loadModelGlb(loaded.glbBuffer)
            modelViewer.transformToUnitCube()

            val asset = modelViewer.asset ?: throw IllegalStateException("Asset missing after load")
            val rm = modelViewer.engine.renderableManager
            for (entity in asset.renderableEntities) {
                if (rm.hasComponent(entity)) rm.setCulling(rm.getInstance(entity), false)
            }
            val animator = modelViewer.animator
            val count = animator?.animationCount ?: 0
            animationNames = (0 until count).map { idx -> animator?.getAnimationName(idx).orEmpty() }
            selectedAnimIndex = 0
            selectedDurationSec = if (count > 0) animator?.getAnimationDuration(0) ?: 0f else 0f
            matchedMeshCount = loaded.meshNames.count { asset.getFirstEntityByName(it) != 0 }
            totalMeshCount = loaded.meshNames.size
            loadTimeMs = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(0L)
            animTimeRef[0] = 0f
            isLoading = false
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            loadFailed = true
            isLoading = false
        }
    }

    // Lifecycle-scoped Choreographer loop; never posts twice, never destroys Engine/ModelViewer manually.
    DisposableEffect(lifecycleOwner, modelViewer, surfaceView) {
        val choreographer = Choreographer.getInstance()
        var isLoopRunning = false
        var isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        var frameCounter = 0
        val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!isLoopRunning) return
                val dt = tracker.recordFrame(frameTimeNanos)
                if (surfaceView.isAttachedToWindow && latestLoaded) {
                    val animator = modelViewer.animator
                    val count = animator?.animationCount ?: 0
                    val idx = latestSelected.coerceIn(0, (count - 1).coerceAtLeast(0))
                    if (animator != null && count > 0) {
                        val duration = animator.getAnimationDuration(idx)
                        if (latestPlaying && duration > 0f) {
                            animTimeRef[0] = wrapAnimationTime(animTimeRef[0] + dt * latestSpeed, duration)
                        }
                        animator.applyAnimation(idx, animTimeRef[0])
                        animator.updateBoneMatrices()
                    }
                    modelViewer.render(frameTimeNanos)
                    if (++frameCounter >= 10) {
                        frameCounter = 0
                        frameStats = tracker.stats()
                    }
                }
                if (isLoopRunning) choreographer.postFrameCallback(this)
            }
        }
        fun startLoop() {
            if (!isLoopRunning && isResumed) { isLoopRunning = true; choreographer.postFrameCallback(frameCallback) }
        }
        fun stopLoop() {
            if (isLoopRunning) {
                isLoopRunning = false
                choreographer.removeFrameCallback(frameCallback)
                tracker.resetLastTimestamp()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { isResumed = true; startLoop() }
            else if (event == Lifecycle.Event.ON_PAUSE) { isResumed = false; stopLoop() }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        startLoop()
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); stopLoop() }
    }

    val reportText = stringResource(
        R.string.diagnostics_anim_report_format,
        animationNames.size, selectedDurationSec, matchedMeshCount, totalMeshCount,
        loadTimeMs, frameStats.avgMs, frameStats.worstMs
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.diagnostics_anim_title),
                        style = leafPick(LocalTextStyle.current) { MaterialTheme.typography.headlineSmall }
                    )
                },
                colors = leafPick(TopAppBarDefaults.topAppBarColors()) { leafTopBarColors() },
                modifier = Modifier.leafTopBarBorder(),
                navigationIcon = {
                    LeafNavIconBox {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("diagnostics_anim_back_button").size(MinTouchTarget)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back))
                        }
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = Spacing16)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Spacing12)
        ) {
            Spacer(modifier = Modifier.height(Spacing4))
            Box(modifier = Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                if (loadFailed) {
                    Text(
                        text = stringResource(R.string.diagnostics_anim_model_missing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("diagnostics_anim_error_text")
                    )
                } else {
                    AndroidView(factory = { surfaceView }, modifier = Modifier.fillMaxSize())
                    if (isLoading) Text(stringResource(R.string.diagnostics_anim_loading), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (animationNames.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Spacing8)
                ) {
                    animationNames.forEachIndexed { idx, rawName ->
                        val label = rawName.ifBlank { stringResource(R.string.diagnostics_anim_unnamed, idx) }
                        FilterChip(
                            selected = selectedAnimIndex == idx,
                            onClick = {
                                selectedAnimIndex = idx
                                selectedDurationSec = modelViewer.animator?.getAnimationDuration(idx) ?: 0f
                                animTimeRef[0] = 0f
                            },
                            label = { Text(label) },
                            modifier = Modifier.defaultMinSize(minHeight = MinTouchTarget)
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing8)) {
                Button(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier.height(MinTouchTarget).testTag("diagnostics_anim_play_toggle")
                ) { Text(stringResource(if (isPlaying) R.string.diagnostics_anim_pause else R.string.diagnostics_anim_play)) }
                FilterChip(
                    selected = speedMultiplier == 0.5f, onClick = { speedMultiplier = 0.5f },
                    label = { Text(stringResource(R.string.diagnostics_anim_speed_half)) },
                    modifier = Modifier.defaultMinSize(minHeight = MinTouchTarget)
                )
                FilterChip(
                    selected = speedMultiplier == 1f, onClick = { speedMultiplier = 1f },
                    label = { Text(stringResource(R.string.diagnostics_anim_speed_one)) },
                    modifier = Modifier.defaultMinSize(minHeight = MinTouchTarget)
                )
            }
            Card(
                shape = leafPick(CardShape) { leafCardShape() },
                colors = leafPick(CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { leafCardColors() },
                border = leafPick(BorderStroke(CardBorderWidth, MaterialTheme.colorScheme.outline)) { leafCardBorder() },
                elevation = CardDefaults.cardElevation(defaultElevation = LocalLeafTokens.current.cardElevation),
                modifier = Modifier.fillMaxWidth().testTag("diagnostics_anim_report_card")
            ) {
                Text(reportText, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(Spacing16))
            }
            OutlinedButton(
                onClick = {
                    clipboardManager.setText(AnnotatedString(reportText))
                    Toast.makeText(context, context.getString(R.string.diagnostics_anim_copied_toast), Toast.LENGTH_SHORT).show()
                },
                shape = leafPick(ButtonDefaults.outlinedShape) { leafButtonShape() },
                colors = leafPick(ButtonDefaults.outlinedButtonColors()) { leafOutlinedButtonColors() },
                border = leafPick(ButtonDefaults.outlinedButtonBorder(enabled = true)) { leafOutlinedButtonBorder() },
                modifier = Modifier.fillMaxWidth().height(MinTouchTarget).testTag("diagnostics_anim_copy_button")
            ) { Text(stringResource(R.string.diagnostics_anim_copy_report)) }
            Spacer(modifier = Modifier.height(Spacing16))
        }
    }
}
