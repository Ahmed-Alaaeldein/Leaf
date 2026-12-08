package com.example.settings.ui

import android.os.Looper
import android.os.SystemClock

/**
 * Abstraction for the background stack-sampling controller so tests can verify
 * gating and lifecycle without spawning threads or calling Looper/StackTrace.
 */
interface StackSamplerControl {
    fun start()
    fun stop()
}

/**
 * Opt-in diagnostics-only daemon sampler (package `com.example.settings.ui`) that polls
 * `Looper.getMainLooper().thread.stackTrace` every 10 ms while a main-thread message has been
 * in flight for >= 15 ms, skipping idle `MessageQueue.nativePollOnce` stacks.
 */
class MainThreadStackSampler(
    private val currentMessageStartUptimeMsProvider: () -> Long,
    private val canContinueSampling: () -> Boolean,
    private val onSampleCaptured: (frames: List<StackSampleFrame>, sampleUptimeMs: Long) -> Unit,
    private val uptimeProvider: () -> Long = { SystemClock.uptimeMillis() },
    private val stackTraceProvider: () -> Array<StackTraceElement> = {
        Looper.getMainLooper().thread.stackTrace
    },
    private val sampleIntervalMs: Long = SAMPLE_INTERVAL_MS,
    private val inFlightThresholdMs: Long = IN_FLIGHT_THRESHOLD_MS
) : StackSamplerControl {

    private val lock = Any()

    @Volatile
    private var running: Boolean = false
    private var workerThread: Thread? = null

    override fun start() {
        if (!canContinueSampling()) return
        synchronized(lock) {
            if (!canContinueSampling() || running) return
            running = true
            val thread = Thread({
                while (running && canContinueSampling()) {
                    try {
                        Thread.sleep(sampleIntervalMs)
                    } catch (_: InterruptedException) {
                        if (!running || !canContinueSampling()) break
                    }
                    if (!running || !canContinueSampling()) break

                    val msgStartMs = currentMessageStartUptimeMsProvider()
                    if (msgStartMs < 0L) continue
                    val nowMs = uptimeProvider()
                    if (nowMs - msgStartMs < inFlightThresholdMs) continue

                    val rawStack = stackTraceProvider()
                    if (rawStack.isEmpty()) continue
                    val frames = rawStack.map { element ->
                        StackSampleFrame(
                            className = element.className.orEmpty(),
                            methodName = element.methodName.orEmpty(),
                            lineNumber = element.lineNumber
                        )
                    }
                    if (StackSampleAggregator.isIdleStack(frames)) continue
                    // Confirm the same message was not already cleared before snapshot
                    if (currentMessageStartUptimeMsProvider() != msgStartMs) continue

                    onSampleCaptured(frames, nowMs)
                }
                running = false
            }, SAMPLER_THREAD_NAME).apply {
                isDaemon = true
            }
            workerThread = thread
            thread.start()
        }
    }

    override fun stop() {
        val threadToInterrupt: Thread?
        synchronized(lock) {
            running = false
            threadToInterrupt = workerThread
            workerThread = null
        }
        threadToInterrupt?.interrupt()
    }

    companion object {
        const val SAMPLE_INTERVAL_MS = 10L
        const val IN_FLIGHT_THRESHOLD_MS = 15L
        const val SAMPLER_THREAD_NAME = "DiagnosticsStackSampler"
    }
}
