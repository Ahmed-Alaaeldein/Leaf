Phase 38B — Main-thread stack sampler (diagnostics only)
- [x] MainThreadStackSampler (com.example.settings.ui): 10ms daemon, >=15ms in-flight gate, skips MessageQueue.nativePollOnce
- [x] AndroidMainLooperMessageSource: @Volatile currentMessageStartUptimeMs on >>>>> Dispatching / <<<<< Finished (zero alloc)
- [x] StackSampleAggregator (pure Kotlin, no Android imports): keys, (no app frame), top-5, category summary, 160-char cap
- [x] DiagnosticsScreen, SettingsViewModel, WorkoutFitnessApplication, strings.xml: Stack sampler switch (in-memory, resets OFF on start/lock), (sampled) UI & Copy
- [x] Pure-JVM tests: StackSampleAggregatorTest (7) + DevOptionsLockTest (3) executed & verified; Robolectric/Compose compiled only (not run)
- [x] CHANGELOG.md & PROGRESS.md updated (app behaviour unchanged)
