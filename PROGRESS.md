Phase 54 Step 0: Feasibility & design report on TextureView for 3D muscle view + Liquid Glass BLUR (PLAN ONLY, 0 code changes)
- [x] Inventoried all 4 `AndroidView` call sites in `app/src/main/java/`: Filament `SurfaceView` (`FilamentMuscleRenderer.kt:339`) across 4 host screens (`Workouts`, `Progress`, `ExerciseDetail`, `Muscle3dLab`), `VideoMediaDisplay` `TextureView` (`VideoMediaDisplay.kt:131`), `ImageView` GIF (`ExerciseDetailScreen.kt:1202`), CameraX `COMPATIBLE` `PreviewView` (`CameraBarcodePreview.kt:80,201`)
- [x] Inspected Filament 1.70.2 `UiHelper` & `TextureViewHandler` bytecode (`attachTo(TextureView)` supported; `onSurfaceTextureSizeChanged` triggers `onNativeWindowChanged`; `mSurface` finalizer note on `detach()`)
- [x] Inspected Compose 1.7.2 `GraphicsLayerV29` + `AndroidViewHolder` + `AndroidViewsHandler` bytecode (`RecordingCanvas` / `RenderNode` captures `TextureView` as HWUI `TextureLayer` unlike `SurfaceView` hole)
- [x] Designed small reversible toggle (`KEY_MUSCLE_3D_TEXTURE_VIEW`, default `false`, Diagnostics-only switch, `BackupModels` Excluded, `diagnostics_*` strings) + telemetry & phone verification checklist
- [x] Confirmed zero production/test/Gradle/resource files modified; no `.git` repo (`NO_GIT_REPO`)
- Done earlier: Phase 53E, 53D, 53C, 53B, 53A, 52B-2, 52B-1, 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
