package com.example.workouts.ui

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Looper
import android.util.Log
import android.util.LruCache
import com.example.workouts.domain.EXERCISE_MEDIA_LOG_TAG
import com.example.workouts.domain.calculateInSampleSize
import com.example.workouts.domain.classifyMediaThrowableReason
import com.example.workouts.domain.formatMediaFailureLog
import com.example.workouts.domain.isVideoAssetPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class VideoFrameAttempt(
    val timeUs: Long,
    val option: Int?
)

fun orderedVideoFrameAttempts(): List<VideoFrameAttempt> = listOf(
    VideoFrameAttempt(timeUs = 0L, option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC),
    VideoFrameAttempt(timeUs = -1L, option = null)
)

fun <T : Any> tryVideoFrameAttempts(
    attempts: List<VideoFrameAttempt> = orderedVideoFrameAttempts(),
    extractor: (VideoFrameAttempt) -> T?
): T? {
    for (attempt in attempts) {
        val frame = extractor(attempt)
        if (frame != null) {
            return frame
        }
    }
    return null
}

internal fun <T : Any> extractVideoFrameWithFallback(
    attempts: List<VideoFrameAttempt> = orderedVideoFrameAttempts(),
    openSource: () -> Unit,
    frameAt: (VideoFrameAttempt) -> T?,
    releaseSource: () -> Unit,
    onFailure: (reason: String) -> Unit
): T? {
    return try {
        openSource()
        val frame = tryVideoFrameAttempts(attempts, frameAt)
        if (frame == null) {
            onFailure("NullDecodeResult")
        }
        frame
    } catch (e: Exception) {
        onFailure(classifyMediaThrowableReason(e))
        null
    } finally {
        try {
            releaseSource()
        } catch (_: Exception) {
        }
    }
}

interface VideoFrameSource {
    fun setAssetDataSource(context: Context, assetPath: String)
    fun frameAtTime(timeUs: Long, option: Int?): Bitmap?
    fun release()
}

class RealVideoFrameSource : VideoFrameSource {
    private var afd: AssetFileDescriptor? = null
    private val retriever = MediaMetadataRetriever()

    override fun setAssetDataSource(context: Context, assetPath: String) {
        val opened = context.assets.openFd(assetPath)
        afd = opened
        retriever.setDataSource(opened.fileDescriptor, opened.startOffset, opened.length)
    }

    override fun frameAtTime(timeUs: Long, option: Int?): Bitmap? {
        return if (option != null) {
            retriever.getFrameAtTime(timeUs, option)
        } else {
            retriever.getFrameAtTime(timeUs)
        }
    }

    override fun release() {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
        try {
            afd?.close()
        } catch (_: Exception) {
        }
        afd = null
    }
}

class ThumbnailCache(
    val maxBytes: Int = 8 * 1024 * 1024,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val frameSourceFactory: () -> VideoFrameSource = { RealVideoFrameSource() },
    private val logger: (tag: String, message: String) -> Unit = { tag, msg -> Log.w(tag, msg) }
) {

    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.allocationByteCount
        }
    }

    private val loggedFailures = mutableSetOf<String>()

    internal fun logFailureOnce(exerciseKey: String, fileName: String, reason: String) {
        val dedupeKey = "$exerciseKey|$fileName"
        val shouldLog = synchronized(loggedFailures) {
            loggedFailures.add(dedupeKey)
        }
        if (shouldLog) {
            logger(
                EXERCISE_MEDIA_LOG_TAG,
                formatMediaFailureLog(
                    exerciseKey = exerciseKey,
                    fileName = fileName,
                    reason = reason
                )
            )
        }
    }

    fun get(key: String): Bitmap? = synchronized(cache) {
        cache.get(key)
    }

    fun put(key: String, bitmap: Bitmap) = synchronized(cache) {
        cache.put(key, bitmap)
    }

    fun size(): Int = synchronized(cache) {
        cache.size()
    }

    fun itemCount(): Int = synchronized(cache) {
        cache.snapshot().size
    }

    fun clear() = synchronized(cache) {
        cache.evictAll()
    }

    fun loadThumbnail(
        context: Context,
        assetPath: String,
        coroutineScope: CoroutineScope,
        exerciseKey: String = "",
        onLoaded: (Bitmap?) -> Unit
    ): Job {
        val cached = get(assetPath)
        if (cached != null) {
            onLoaded(cached)
            return Job().apply { complete() }
        }

        return coroutineScope.launch {
            val fileName = assetPath.substringAfterLast('/')
            val bitmap = try {
                withContext(dispatcher) {
                    if (Looper.myLooper() != null && Looper.myLooper() == Looper.getMainLooper()) {
                        throw IllegalStateException("Thumbnail decoding must run off the main thread")
                    }
                    decodeAssetBitmapInternal(context, assetPath, exerciseKey, targetPx = 160)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logFailureOnce(exerciseKey, fileName, classifyMediaThrowableReason(e))
                null
            }

            coroutineContext.ensureActive()

            if (bitmap != null) {
                put(assetPath, bitmap)
            }
            onLoaded(bitmap)
        }
    }

    fun decodeAssetBitmap(context: Context, assetPath: String, targetPx: Int = 160): Bitmap? {
        return decodeAssetBitmapInternal(context, assetPath, exerciseKey = "", targetPx = targetPx)
    }

    internal fun decodeAssetBitmapInternal(
        context: Context,
        assetPath: String,
        exerciseKey: String,
        targetPx: Int = 160
    ): Bitmap? {
        if (isVideoAssetPath(assetPath)) {
            return decodeVideoFrameBitmap(context, assetPath, exerciseKey, targetPx)
        }
        val fileName = assetPath.substringAfterLast('/')
        return try {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }

            val sampleSize = calculateInSampleSize(options.outWidth, options.outHeight, targetPx)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
            val bmp = context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
            if (bmp == null) {
                logFailureOnce(exerciseKey, fileName, "NullDecodeResult")
            }
            bmp
        } catch (e: Exception) {
            logFailureOnce(exerciseKey, fileName, classifyMediaThrowableReason(e))
            null
        }
    }

    internal fun decodeVideoFrameBitmap(
        context: Context,
        assetPath: String,
        exerciseKey: String = "",
        targetPx: Int = 160
    ): Bitmap? {
        val fileName = assetPath.substringAfterLast('/')
        val source = try {
            frameSourceFactory()
        } catch (e: Exception) {
            logFailureOnce(exerciseKey, fileName, classifyMediaThrowableReason(e))
            return null
        }
        val rawFrame = extractVideoFrameWithFallback(
            openSource = { source.setAssetDataSource(context, assetPath) },
            frameAt = { attempt -> source.frameAtTime(attempt.timeUs, attempt.option) },
            releaseSource = { source.release() },
            onFailure = { reason -> logFailureOnce(exerciseKey, fileName, reason) }
        ) ?: return null

        val sampleSize = calculateInSampleSize(rawFrame.width, rawFrame.height, targetPx)
        return if (sampleSize > 1) {
            val scaledWidth = (rawFrame.width / sampleSize).coerceAtLeast(1)
            val scaledHeight = (rawFrame.height / sampleSize).coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(rawFrame, scaledWidth, scaledHeight, true)
            if (scaled !== rawFrame) {
                rawFrame.recycle()
            }
            scaled
        } else {
            rawFrame
        }
    }
}
