Phase 38C — Release-like build type for measuring (build config only)
- [x] app/build.gradle.kts: added releaseLike (initWith release, isDebuggable=false, isMinifyEnabled=false, isShrinkResources=false [R8 deferred])
- [x] releaseLike uses signingConfigs.getByName("debugConfig") (${rootDir}/debug.keystore), matching buildTypes.debug; no suffixes; matchingFallbacks += release
- [x] Verified existing debug, release, and signingConfigs unchanged
- [x] Verified BuildConfig.DEBUG does not gate Diagnostics, Developer options, or stack sampler (only Muscle3dLab 17-region debug table)
- [x] CHANGELOG.md (Phase 38C at top) & PROGRESS.md updated (<= 8 lines)
