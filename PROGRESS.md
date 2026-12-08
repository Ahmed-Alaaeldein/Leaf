Phase 38B — Main-thread stack sampler & 3D session caller logging (diagnostics only)
- [x] MainThreadStackSampler (com.example.settings.ui): 10ms daemon, >=15ms in-flight gate, skips MessageQueue.nativePollOnce
- [x] AndroidMainLooperMessageSource: @Volatile currentMessageStartUptimeMs on >>>>> Dispatching / <<<<< Finished (zero alloc)
- [x] StackSampleAggregator (pure Kotlin, no Android imports): keys, top-5, categories, 160-char cap, formatCallChain (Part B)
- [x] DiagnosticsScreen, SettingsViewModel, WorkoutFitnessApplication, strings.xml: Stack sampler switch (resets OFF on start/lock)
- [x] FilamentMuscleRenderer (Part B): Muscle3dPerf HIT/MISS/session_init append `from=<x>` gated by developerOptionsUnlocked
- [x] Pure-JVM tests: StackSampleAggregatorTest (8) + DevOptionsLockTest (3) run; Robolectric/Compose compiled only (not run)
