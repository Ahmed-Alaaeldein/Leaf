package com.example.workouts.ui

import android.graphics.SurfaceTexture
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.workouts.domain.EXERCISE_MEDIA_LOG_TAG
import com.example.workouts.domain.classifyMediaThrowableReason
import com.example.workouts.domain.formatMediaFailureLog

@Composable
fun VideoMediaDisplay(
    assetPath: String,
    modifier: Modifier = Modifier,
    exerciseKey: String = "",
    fileName: String = assetPath.substringAfterLast('/'),
    onFailureLogged: (fileName: String, reason: String) -> Unit = { f, reason ->
        Log.e(
            EXERCISE_MEDIA_LOG_TAG,
            formatMediaFailureLog(exerciseKey = exerciseKey, fileName = f, reason = reason)
        )
    },
    playerFactory: () -> VideoPlayerHandle = { RealVideoPlayerHandle() }
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val mediaDesc = stringResource(R.string.content_desc_exercise_media)

    var videoWidth by remember(assetPath) { mutableIntStateOf(0) }
    var videoHeight by remember(assetPath) { mutableIntStateOf(0) }
    var failureReason by remember(assetPath) { mutableStateOf<String?>(null) }

    val adapter = remember(assetPath) {
        val handle = try {
            playerFactory()
        } catch (e: Exception) {
            failureReason = classifyMediaThrowableReason(e)
            null
        }
        handle?.let {
            VideoPlaybackAdapter(
                player = it,
                onVideoSizeChanged = { width, height ->
                    videoWidth = width
                    videoHeight = height
                },
                onError = { reason ->
                    failureReason = reason
                }
            )
        }
    }

    LaunchedEffect(exerciseKey, assetPath, failureReason) {
        val reason = failureReason
        if (reason != null) {
            onFailureLogged(fileName, reason)
        }
    }

    DisposableEffect(lifecycleOwner, adapter, assetPath) {
        if (adapter == null) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                adapter.onLifecycleEvent(event)
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                adapter.onLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }
            adapter.prepare(context, assetPath)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                adapter.dispose()
            }
        }
    }

    if (failureReason != null || adapter == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
        ) {
            MediaLoadErrorPlaceholder()
        }
        return
    }

    key(assetPath) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = modifier.semantics { contentDescription = mediaDesc }
        ) {
            val fittedPx = fitInside(
                containerW = constraints.maxWidth,
                containerH = constraints.maxHeight,
                videoW = videoWidth,
                videoH = videoHeight
            )
            val widthDp = with(density) { fittedPx.width.toDp() }
            val heightDp = with(density) { fittedPx.height.toDp() }

            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).apply {
                        var activeSurface: Surface? = null
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) {
                                activeSurface?.release()
                                val created = Surface(surfaceTexture)
                                activeSurface = created
                                adapter.onSurfaceAvailable(created)
                            }

                            override fun onSurfaceTextureSizeChanged(
                                surfaceTexture: SurfaceTexture,
                                width: Int,
                                height: Int
                            ) {
                            }

                            override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                                adapter.onSurfaceDestroyed()
                                activeSurface?.release()
                                activeSurface = null
                                return true
                            }

                            override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) {
                            }
                        }
                    }
                },
                modifier = Modifier
                    .size(widthDp, heightDp)
                    .testTag("exercise_detail_video_view")
            )
        }
    }
}
