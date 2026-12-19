Phase 54A: Diagnostics switch for TextureView 3D rendering so Liquid Glass BLUR works on Workouts/Progress/Exercise
- [x] Added `muscle3dTextureViewEnabled` (default `false`, key `muscle_3d_texture_view`, `BackupModels` `Excluded`, `diagnostics_*` strings, `DiagnosticsScreen` switch)
- [x] Added `LocalMuscle3dUseTextureView` composition local wired in `MainScreen` (`surfaceViewRoutes = emptySet()` when enabled) & `FilamentMuscleViewportFactory.Render` (`key(viewportView)`)
- [x] Updated `FilamentMuscleSession` (`SurfaceView`/`TextureView` `UiHelper.attachTo`, `flushAndWait()` on `TextureView` swapchain rebuild, `view=` in `Muscle3dPerf` logs)
- [x] Added 5 tests (`AppVisualThemeBackupTest`, `GlassTierResolverTest`, `TextureViewGlassTest`, `DiagnosticsScreenTest`); `compile_applet` succeeded
- [x] Full `:app:testDebugUnitTest` (offline SDK 36): `334` suites, `2106` tests, `2106` passed, `0` failed, `0` errors, `0` skipped; `NO_GIT_REPO`
- Done earlier: Phase 54 Step 0, 53E, 53D, 53C, 53B, 53A, 52B-2, 52B-1, 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
