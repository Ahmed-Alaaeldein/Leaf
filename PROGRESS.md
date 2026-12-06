Phase 36B — Tab-lag fixes (F4 + F3 + F1 + Muscle3dPerf instrumentation)
- [x] C1: Muscle3dPerf Log.i + elapsedRealtime for engine_setup, asset_load, destroy_swapchain, destroy_rest, HIT/MISS/RELEASED
- [x] C2/C3: Muscle3dEngineHolder + Muscle3dSessionResetController (per-visit Surface/SwapChain/UiHelper/DisplayHelper; pure-JVM reset)
- [x] C4/C5: WorkoutFitnessApplication.onTrimMemory release (UI_HIDDEN / RUNNING_CRITICAL); coordinator & screen invariants
- [x] C6: ResumedOnly3dViewportHost cold-start MISS deferral via withFrameNanos; immediate mount on HIT
- [x] C7: ProgressViewModel WhileSubscribed(5_000L) + <60s/same-day/same-permission resume throttle
- [x] C10/C11: Muscle3dResetLeakTest + ProgressResumeThrottleTest added; CHANGELOG.md updated
