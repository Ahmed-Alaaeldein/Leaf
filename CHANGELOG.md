# Changelog
Newest phase first. Seeded from phase reviews; earlier phases (before 12H) are not listed.

## Phase 57E — Fix Exercise Animation Test Screen (Glass SurfaceView Route, TextureView Support, Camera Gestures & Layout)
Changed
- `app/src/main/java/com/example/ui/glass/GlassTierResolver.kt`: added `"exercise_animation_test"` to `SURFACE_VIEW_ROUTES` (no other change).
- `app/src/main/java/com/example/muscle3d/ui/ExerciseAnimationTestLogic.kt`: added pure-Kotlin `ExerciseAnimCameraState`, `ExerciseAnimEyePosition`, and `ExerciseAnimCameraMath` (defaults `yaw = 0.0`, `pitch = 0.12`, `distance = 2.7`, `target = (0,0,0)`; limits `distance` `1.15..6.5`, `pitch` `-1.43..1.43`; orbit sensitivity `0.0085` rad/px; `FOV_Y_DEGREES = 46.4`).
- `app/src/main/java/com/example/muscle3d/ui/ExerciseAnimationTestScreen.kt`: honours `LocalMuscle3dUseTextureView` (`TextureView` vs `SurfaceView`), passes `manipulator = null` to `ModelViewer`, removes `setOnTouchListener(mv)`, wraps `AndroidView` in `key(viewportView)`, resets loading/model metadata and `animTimeRef[0]` on view/model change, calls `transformToUnitCube(Float3(0f, 0f, 0f))` and applies `camera.lookAt(...)` after load and every gesture, installs custom touch listener matching `FilamentMuscleRenderer` (one-finger orbit, pinch zoom, two-finger pan via `Muscle3dPanMath.applyScreenPan`, double-tap reset, `requestDisallowInterceptTouchEvent`, no tap-to-pick), and moves the viewport outside `verticalScroll` (`weight(0.6f)` viewport box above `weight(0.4f)` scrolling controls column).

Tests
- `app/src/test/java/com/example/ui/glass/GlassTierResolverTest.kt`: added `exerciseAnimationTestDowngradesBlurAndRefractToStatic`.
- `app/src/test/java/com/example/muscle3d/ui/ExerciseAnimationTestLogicTest.kt`: added camera math tests (`defaultEyePositionMatchesSphericalFormula`, `orbitDirectionAndPitchClampMatchReference`, `zoomClampsDistanceAndIgnoresInvalidFactors`, `resetRestoresDefaultPoseAndTarget`).

Not modified
- `FilamentMuscleRenderer.kt`, `Muscle3dPanMath.kt`, `.glb` files, JSON assets, Blender files, Gradle files, dependencies, permissions, and keystores untouched. No `.glb` file created.

## Phase 57D — Diagnostics "Exercise Animation Test" Screen
Added
- `app/src/main/java/com/example/muscle3d/ui/ExerciseAnimationTestScreen.kt`: Diagnostics-only screen using its own Filament `ModelViewer` on a `SurfaceView` (`Utils.init()`, `IndirectLight` 1-band white intensity `30000`, neutral grey clear color, `surfaceView.setOnTouchListener(modelViewer)`, culling disabled on all renderable entities). Loads `assets/models/exercise_anim_test_v4.glb` on `Dispatchers.IO` into a direct `ByteBuffer` and calls `loadModelGlb` + `transformToUnitCube` on main thread; shows string error message if missing/unreadable without crashing. Lifecycle-scoped `Choreographer` loop (`ON_RESUME`/`ON_PAUSE`/dispose, guarded against double posting) runs `applyAnimation`, `updateBoneMatrices`, and `modelViewer.render` without manual Engine/ModelViewer destruction. Includes animation selector buttons, Play/Pause, 0.5x/1x speed chips, stats panel (`animations`, `duration`, `mesh names matched: X / Y`, `load time`, last-120 avg/worst frame interval), and `Copy report` button.
- `app/src/main/java/com/example/muscle3d/ui/ExerciseAnimationTestLogic.kt`: pure-Kotlin helpers (`wrapAnimationTime`, `FrameIntervalTracker`, pure-JVM `collectMeshNamesFromRegionsJson`) with no Android dependencies.
- `app/src/test/java/com/example/muscle3d/ui/ExerciseAnimationTestLogicTest.kt`: 6 pure-JVM unit tests covering time wrapping, 120-frame avg/worst tracking, pause-gap reset, JSON escape handling, invalid/missing JSON, and parsing the bundled `muscle3d_mesh_map.json`.

Changed
- `app/src/main/java/com/example/ui/navigation/Screen.kt`: added `Screen.ExerciseAnimationTest` (`route = "exercise_animation_test"`).
- `app/src/main/java/com/example/ui/MainScreen.kt`: wired `onNavigateToExerciseAnimation` from `Screen.Diagnostics` and added `composable(Screen.ExerciseAnimationTest.route)`.
- `app/src/main/java/com/example/settings/ui/DiagnosticsScreen.kt`: added `onNavigateToExerciseAnimation: () -> Unit = {}` parameter and button with `testTag("diagnostics_exercise_anim_button")`.
- `app/src/main/res/values/strings.xml`: added English-only `diagnostics_exercise_anim_button` and `diagnostics_anim_*` strings (`diagnostics_*` prefix is skipped in `values-ar/` by `ArabicStringsParityTest`).

Not modified
- `FilamentMuscleRenderer.kt`, `Muscle3dViewport.kt`, `Muscle3dEngineHolder`, `muscle3d_mesh_map.json`, databases, Gradle files, permissions, and keystores untouched. No `.glb` file added.

## Phase 56B — Experimental `REFRACT` Glass Tier (Diagnostics-Selectable Only)
Changed
- `app/src/main/java/com/example/ui/glass/GlassTierResolver.kt:30-46`: removed `sdkInt >= TIRAMISU -> GlassTier.REFRACT` from `resolveGlassTier` so automatic selection returns at most `GlassTier.BLUR` (API 31+) or `STATIC` (<=30). Kept `applyForcedTier` `sdkCap` (`:73-77`) allowing explicit Diagnostics override `REFRACT` on API 33+ (capped to `BLUR` on 31–32, `STATIC` on <=30); `SURFACE_VIEW_ROUTES` downgrade untouched.
- `app/src/main/java/com/example/ui/glass/GlassBackdrop.kt:44-130,205-213,256-326`: added `LiquidGlassRefractTokens` (`REFRACT_BLUR_RADIUS = 6.dp`, `REFRACT_EDGE_BAND_DP = 14.dp`, `REFRACT_STRENGTH_DP = 10.dp`, `REFRACT_TINT_ALPHA_DELTA = 0.12f`, `REFRACT_TINT_ALPHA_FLOOR = 0.87f`), single-pass single-tap `LIQUID_GLASS_REFRACT_AGSL` (guarded `bandPx` and zero-length direction), lazy/cached `RefractEffectCache` (`RuntimeShader` created once, uniforms/chain rebuilt only when size or params change, `createChainEffect(blurEffect, shaderEffect)` applies shader first on sharp backdrop then `6.dp` blur), `buildBackdropRenderEffect` testable fallback seam (any non-`VirtualMachineError` `Throwable` calls `state.reportFailure` and falls back to `BLUR`), and `glassTier: GlassTier = GlassTier.BLUR` parameter on `Modifier.glassBackdropEffect`.
- `app/src/main/java/com/example/ui/glass/LiquidGlassTint.kt:32-55`: added `glassTier: GlassTier = GlassTier.STATIC` to `resolveLiquidGlassTintPalette`; `REFRACT` applies `minOf(baseAlpha, maxOf(REFRACT_TINT_ALPHA_FLOOR, baseAlpha - REFRACT_TINT_ALPHA_DELTA))`, leaving `BLUR`/`STATIC`/`OFF` untouched. Floor raised from `0.66f` to `0.87f` because `0.66f..0.86f` fail WCAG 4.5:1 for Classic Dark unselected (`#9CA3AF` on `#171A21`) over pure white (`0.87f` -> `4.64:1`). Resulting `REFRACT` alphas: Classic Light `0.82f`, Classic Dark `0.87f`, Editorial Light `0.78f`, Editorial Dark `0.78f`.
- `app/src/main/java/com/example/ui/MainBottomBar.kt:220-252`: synced effective `glassTier.name` to `TabSwitchDiagnosticsTracker` via `SideEffect`, passed `glassTier` into `resolveLiquidGlassTintPalette` and `glassBackdropEffect`, removed temporary Phase 50A-3B-1 comment.
- `app/src/main/java/com/example/settings/ui/DiagnosticsScreen.kt:375-382,855`: added `glassTierName` (`@Volatile`, default `"OFF"`) + `setGlassTierName` and printed `"Glass tier: <tier>"` in `TabSwitchDiagnosticsTracker.formatForClipboard()` header.
- `app/src/main/res/values/strings.xml:1058`: updated `diagnostics_glass_tier_refract` to `"REFRACT (experimental)"` (`diagnostics_*` prefix is excluded from `values-ar/` per `ArabicStringsParityTest.kt:45`).

Tests & Verification
- Added `app/src/test/java/com/example/ui/glass/GlassRefractTest.kt` (`4` tests: `shaderThrowFallsBackToBlurAndReports`, `api32SkipsRefractAndReturnsBlur`, `api30ReturnsNullEffect`, `refractSuccessReturnsRefractEffect`).
- Updated `app/src/test/java/com/example/ui/glass/GlassTierResolverTest.kt` (`13` tests: API 33 auto -> `BLUR`, added `autoNeverReturnsRefractOnAnyApi`, `emptySetKeepsRefractOn3dRoutes`).
- Updated `app/src/test/java/com/example/ui/glass/LiquidGlassContrastTest.kt` (`3` tests: added `refractTintUsesFloorAndPassesWcag45`, `blurAndStaticKeepBaseTintAlpha`).
- Updated `app/src/test/java/com/example/settings/ui/DiagnosticsScreenTest.kt` (`21` tests: added `clipboardHeaderIncludesGlassTier`).
- Full `:app:testDebugUnitTest` (offline SDK 36 at `/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7`): `337` suites, `2126` tests, `2126` passed, `0` failed, `0` errors, `0` skipped (`MainBottomBarGlassTierTest` `7/7`, `ArabicStringsParityTest` `5/5`). Exec stream timed out after reports finished; totals parsed from XML timestamps `2026-12-21T07:35:47Z`.
- Not verified here: AGSL shader compilation (Robolectric does not compile AGSL), visual look, GPU frame cost, or `TextureView` interplay on physical device (`NO_GIT_REPO`).

## Phase 56B Step 0 — REFRACT Feasibility (Read-Only Investigation)
Scope
- Read-only; **0** production, test, resource, or Gradle files edited; **0** dependencies added; `NO_GIT_REPO`.

Evidence Checked
- App source: `GlassTierResolver.kt:1-187`, `GlassBackdrop.kt:1-195`, `GlassBackdropGeometry.kt:1-59`, `LiquidGlassTint.kt:1-63`, `MainBottomBar.kt:215-310`, `MainScreen.kt:318-366,1245-1306`, `FilamentMuscleRenderer.kt:315-420,890-1020`, `DiagnosticsScreen.kt:832-896,1005-1085,1301-1374`, `Dimens.kt:10,12,18,27`, `app/build.gradle.kts:1-178`, `gradle/libs.versions.toml:1-113`.
- Bytecode (`javap`):
  - `android.jar` (`compileSdk 36.1`): `android.graphics.RenderEffect` exposes `createRuntimeShaderEffect(RuntimeShader, String)`, `createChainEffect(RenderEffect, RenderEffect)`, `createBlurEffect(...)`; `android.graphics.RuntimeShader` exposes `setInputShader`, `setInputBuffer`, `setFloatUniform`, `setIntUniform`, `setColorUniform`; `View.setRenderEffect` and `RenderNode.setRenderEffect` present.
  - Resolved Compose cache (`ui-graphics-release-runtime.jar`, `ui-release-runtime.jar`, `material3-release-runtime.jar` under BOM `2024.09.00`): `AndroidRenderEffect_androidKt.asComposeRenderEffect(android.graphics.RenderEffect)`, `AndroidRenderEffect`, `BlurEffect`, `BrushKt.ShaderBrush(Shader)`, `GraphicsLayer.setRenderEffect`, `GraphicsLayerScope.setRenderEffect/getSize/setClip/setCompositingStrategy`, `NavigationBarTokens.ContainerHeight = 80.0.dp`. Note `ui-graphics-android` cache contains both `1.7.0` and `1.7.2`.
  - `filament-android-1.70.2-runtime.jar`: `UiHelper` defaults `mOpaque = true`; `attachTo(TextureView)` calls `textureView.setOpaque(true)` and installs `UiHelper$TextureViewHandler` (`SurfaceTextureListener`).
- Official docs (`android docs fetch`): `agsl/using-agsl`, `agsl/index`, `compose/graphics/blur/overview`, `jetpack-compose-performance/references/graphics-performance`, `media3/ui/surface`.

Summary Conclusions
- Q1–Q3: All APIs needed to chain an AGSL `RuntimeShader` onto `BlurEffect` via `RenderEffect.createChainEffect` + `.asComposeRenderEffect()` on the existing bar-sized `graphicsLayer` exist in Compose 1.7 (BOM `2024.09.00`) + API 33 SDK; **no Compose upgrade needed**. `GlassTierResolver.kt:42-46,73-78` already caps `REFRACT` to `BLUR` (API 31–32) and `STATIC` (<=30).
- Q4: `SURFACE_VIEW_ROUTES` stay downgraded to `STATIC` (`MainScreen.kt:1255-1260`). On `TextureView` mode (`muscle_3d_texture_view` ON), `TextureView` renders through the app's HW-accelerated `RenderNode` hierarchy, so `GraphicsLayer` recording + `RenderEffect` refraction is expected to work without extra layers — though actual GPU/driver behavior with Filament `TextureView` is unverified here.
- Q5–Q6: Bar backdrop covers `(width - 16.dp) × (80.dp + bottom nav inset)` (roughly `~228k–620k` pixels across `2.75x–3.5x` densities). Exact GPU frame time and visual artifacts cannot be measured in this container. Conditional **GO** for a minimal single-pass UV-distortion `RuntimeShader` chained on `BlurEffect` (API 33+, gated by existing `REFRACT` Diagnostics chip, keeping `STATIC` fallback on failure).

## Phase 56A — Fix Missing `waitForTag` Waits in `breakdownSheetShowsFloorAndEstimateNotesOnlyWhenApplicable` (Test-Only)
Changed
- `app/src/test/java/com/example/hydration/HydrationUiAndViewModelsTest.kt:573-575`: added `waitForTag("diary_hydration_card")` immediately before clicking `diary_hydration_card` and `waitForTag("hydration_log_empty")` immediately after the click, matching sibling tests (`:420`, `:634`, `:638`, `:656`, `:703`). No production code, other tests, timeouts, retries, or Robolectric config changed.

Evidence & Audit
- `DiaryScreen.kt:155-156,383-390` collects `viewModel.hydrationState` and `viewModel.hydrationEntries` via `collectAsStateWithLifecycle()` and renders `HydrationDetailSheet` inside a `ModalBottomSheet` (`HydrationDiaryComponents.kt:332-514`). `DiaryViewModel.kt:215-233` defines both as async `StateFlow`s (`hydrationState` starts at `HydrationState.Disabled` with `SharingStarted.WhileSubscribed(5000)`; `hydrationEntries` observes `waterLogRepository.observeByDate`).
- Audit of `HydrationUiAndViewModelsTest.kt`: among `diary_hydration_card`, `hydration_log_empty`, and `hydration_breakdown_*`, only `breakdownSheetShowsFloorAndEstimateNotesOnlyWhenApplicable` lacked `waitForTag` before reading/clicking them (`:573,576-582`). Separately, `dayReportShowsHydrationLineOnFoodDayWhenEnabled` (`:808-809`) and `dayReportShowsHydrationLineOnEmptyAndFoodDaysWhenEnabled_andHidesWhenDisabled` (`:966-967`) read `day_report_*` after only `composeRule.waitForIdle()`, and `customDialogRejectsOutOfRange_andPastDateLogsToSelectedEpochDay` (`:512,515`) reads local dialog tags after `waitForIdle()`; left untouched per stop rule.
- Verification (offline SDK 36 at `/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7`):
  - `HydrationUiAndViewModelsTest` 5 consecutive runs: Run 1 `10/10` (`14.218s`), Run 2 `10/10` (`14.565s`), Run 3 `10/10` (`16.079s`), Run 4 `10/10` (`12.263s`), Run 5 `10/10` (`12.729s`) — all `0` failed, `0` errors, `0` skipped.
  - Full `:app:testDebugUnitTest`: `336` suites, `2117` tests, `2117` passed, `0` failed, `0` errors, `0` skipped (`2m 31s`).
- Caveat: the original failure is timing-dependent, so these runs cannot prove it never recurs; they show it passes here (`NO_GIT_REPO`).

## Phase 55C — Fix ML Kit Barcode Registrar Constructor Stripped by R8 (`releaseLike`)
Root Cause (Proven from `configuration.txt`, `usage.txt`, `dexdump`, `javap`)
- Merged manifest (`app/build/intermediates/merged_manifest/releaseLike/processReleaseLikeMainManifest/AndroidManifest.xml`) declares `MlKitInitProvider` and `MlKitComponentDiscoveryService` with 3 `com.google.firebase.components:*` meta-data registrars: `com.google.mlkit.vision.barcode.internal.BarcodeRegistrar`, `com.google.mlkit.vision.common.internal.VisionCommonRegistrar`, and `com.google.mlkit.common.internal.CommonComponentRegistrar`.
- `MlKitContext.zzb` (`common-18.11.0-runtime.jar`) calls `ComponentDiscovery.forContext(..., MlKitComponentDiscoveryService.class).discoverLazy()`. `ComponentDiscovery.instantiate(String)` (`firebase-components-16.1.0`) executes `Class.forName(name)` -> `ComponentRegistrar.class.isAssignableFrom(cls)` -> `getDeclaredConstructor().newInstance()`.
- `firebase-components-16.1.0/proguard.txt` only contains `-keep class * implements com.google.firebase.components.ComponentRegistrar` (no `{ <init>(); }`), so R8 stripped `public void <init>()` from all 3 registrars (`usage.txt` + `dexdump`), causing `BarcodeScanning.getClient(options)` -> `MlKitContext.get(zzg.class)` to return `null` and throw NPE reading inlined `zzg.zza`.

Changed
- `app/proguard-rules.pro:26-30`: added minimal keep rule `-keep class com.google.mlkit.** implements com.google.firebase.components.ComponentRegistrar { <init>(); }`. No production Kotlin, resource, or Gradle file changed; `release` and `debug` untouched.

Verification
- Rebuilt `./gradlew :app:assembleReleaseLike -PminifyReleaseLike=true -x lintVitalReleaseLike`: `0` R8 warnings, no `missing_rules.txt`.
- `seeds.txt` now contains `CommonComponentRegistrar()`, `BarcodeRegistrar()`, and `VisionCommonRegistrar()`. `dexdump` confirms all 3 classes exist in `classes.dex` with both `<init>()V` and `getComponents()Ljava/util/List;`, and `usage.txt` only removes `public static final synthetic int zza`.
- Size (`app/build/outputs/apk/releaseLike/app-releaseLike.apk`): `24,975,935` B (`0` B APK delta vs Phase 55B `24,975,935` B; `-10,314,291` B vs unshrunk `35,290,226` B); `classes.dex` `7,582,544` -> `7,582,672` B (`+128` B).
- Manifest-only class audit (`dexdump` on shrunk `classes.dex`): all 23 real manifest classes (`WorkoutFitnessApplication`, `MainActivity`, `PermissionsRationaleActivity`, `ReminderReceiver`, `ReminderRescheduleReceiver`, `TodayWidgetProvider`, `TodayFoodDiaryMidnightReceiver`, `HealthDataSdkService`, `MetadataHolderService`, `Camera2Config$DefaultProvider`, `MlKitComponentDiscoveryService`, `MlKitInitProvider`, `GoogleApiActivity`, `InitializationProvider`, `EmojiCompatInitializer`, `ProcessLifecycleInitializer`, `ProfileInstallerInitializer`, `MultiInstanceInvalidationService`, `ProfileInstallReceiver`, `TransportBackendDiscovery`, `CctBackendFactory`, `JobInfoSchedulerService`, `AlarmManagerSchedulerBroadcastReceiver`) are `PRESENT` with `<init>()V`. The 3 `ABSENT` manifest names (`MainActivityAliasA`, `MainActivityAliasB`, `ViewPermissionUsageActivity`) are `<activity-alias>` entries whose target activities are present.
- Full `:app:testDebugUnitTest` (offline SDK 36 at `/home/appuser/.m2/...`, does not run R8): `336` suites, `2117` tests, `2117` passed, `0` failed, `0` errors, `0` skipped.
- Not verified here: cannot run the app on a phone in this container; smoke-test barcode scanning in the rebuilt shrunk APK (`NO_GIT_REPO`).

## Phase 55B — R8 Shrink+Optimize for `releaseLike` Behind `-PminifyReleaseLike=true` (Default OFF)
Changed
- `app/build.gradle.kts:54-62`: gated `isMinifyEnabled = minify` and `isShrinkResources = minify` on `providers.gradleProperty("minifyReleaseLike").orNull == "true"` strictly for `releaseLike` (with `proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")`). `release` remains `isMinifyEnabled = false` (`:42-50`).
- `app/proguard-rules.pro:23-24`: added `-dontobfuscate` under comment `# Phase 55B: shrink+optimize only; no renaming (reflection/JSON safety, readable stack traces)`. Zero additional keep rules and no `res/raw/keep.xml` needed.

Evidence & R8 Audit (`app/build/outputs/mapping/releaseLike/`)
- `./gradlew :app:assembleReleaseLike -PminifyReleaseLike=true -x lintVitalReleaseLike`: `BUILD SUCCESSFUL`, `0` R8 warnings/errors, no `missing_rules.txt`.
- **Moshi/Retrofit/Coil:** commented out in `app/build.gradle.kts:139-155,170`; `0` references in `app/src/main/java/`. All JSON parsing uses `org.json.JSONObject`/`JSONArray`.
- **Room:** consumer rules (`room-runtime-release/proguard.txt`, `configuration.txt:608`) keep `* extends androidx.room.RoomDatabase { void <init>(); }`. All 5 `*_Impl` DB classes are in `seeds.txt` and `classes.dex`; `AutoMigration_*_Impl` classes were inlined into `UserDatabase_Impl.createAutoMigrations` (`mapping.txt:333286-333288`) and `BaseRoomConnectionManager.onMigrate` (`mapping.txt:291559-291563`).
- **Filament:** all 3 AARs (`filament-android`, `gltfio-android`, `filament-utils-android` `1.70.2`) ship identical consumer rules (`configuration.txt:617-649,809-874`). Native `.so` inspection confirmed `Material$Parameter`, `NioUtils`, `View$InternalOnPickCallback`, `Material`, `MaterialInstance`, `MaterialProvider$MaterialKey`, `HDRLoader`, and `KTX1Loader` are all in `seeds.txt` and `classes.dex`; `ImageDiff$Result`/`Status` are absent because `ImageDiff` has `0` app references.
- **ML Kit / CameraX / Health Connect / Coroutines:** all ship consumer rules included in `configuration.txt:151-264,667-721`.
- **Reflection & Resources:** `0` matches in `app/src/main/java/` for `getIdentifier`, `Class.forName`, `ServiceLoader`, `java.lang.reflect`, `openRawResource`, `R.raw.*`. `RealHealthConnectBodyMeasurementsReader.kt:42,134` passes typed `KClass<T>` (`WeightRecord::class`, etc.) to `ReadRecordsRequest`. Enum `valueOf(String)` kept by `proguard-android-optimize.txt` (`configuration.txt:46-48`). All muscle/exercise/body-map assets live under `assets/` (not shrunk); all 4 `mipmap/ic_launcher_{a,b}{,_round}` are marked reachable in `resources.txt`; `0` app `drawable`/`raw`/`font`/`mipmap` resources were removed.
- **Size (`app/build/outputs/apk/releaseLike/app-releaseLike.apk`):**
  - Default (no property): `35,290,226` bytes; uncompressed DEX `38,041,232` bytes (`4` files, compressed `13,255,606`).
  - `-PminifyReleaseLike=true`: `24,975,935` bytes (`-10,314,291` / `-29.2%`); uncompressed DEX `7,582,544` bytes (`1` file, `-30,458,688` / `-80.1%`, compressed `3,353,386` / `-74.7%`).
- **Verification:** `:app:testDebugUnitTest` (offline SDK 36 at `/home/appuser/.m2/...`, debug/no R8) `336` suites, `2117` tests, `2117` passed, `0` failed, `0` errors, `0` skipped. Runtime behavior of the shrunk APK is NOT verified here and must be smoke-tested on device (`NO_GIT_REPO`).

## Phase 55A — Content-Capture Opt-Out A/B Switch, Profileable `releaseLike`, Optional Compose Compiler Reports
Verified bytecode (`ui-release/jars/classes.jar`, `ui-android` BOM `2024.09.00`)
- `androidx.compose.ui.contentcapture.ContentCaptureManager` is `@ExperimentalComposeUiApi` (`ACC_PUBLIC ACC_INTERFACE`). `ContentCaptureManager$Companion.isEnabled(): Boolean` and `setEnabled(Boolean)` are `ACC_PUBLIC ACC_FINAL` with `@ExperimentalComposeUiApi`, no `@InternalComposeUiApi`/`@RestrictTo`, and no `$ui_release` name mangling; `AndroidContentCaptureManager.isEnabled$ui_release()` checks `Companion.isEnabled() && contentCaptureSession != null` at lines 183, 417, 439, and 2078.

Added
- `app/src/releaseLike/AndroidManifest.xml` (`6` lines): `<profileable android:shell="true" />` scoped strictly to `releaseLike` (`grep` on merged manifests confirms present only at `app/build/intermediates/merged_manifest/releaseLike/processReleaseLikeMainManifest/AndroidManifest.xml:66`, absent in `debug`/`release`).
- `app/src/test/java/com/example/settings/data/ContentCaptureSettingTest.kt`: `4` Robolectric/unit tests (`defaultContentCaptureDisabledIsTrue`, `contentCapturePrefPersistsReload`, `contentCaptureExcludedFromBackup`, `startupAppliesContentCapturePolicy`).

Changed
- `app/src/main/java/com/example/settings/data/AppSettings.kt:315-317,923-933,1110`: added `composeContentCaptureDisabled` (`StateFlow<Boolean>`, default `true`), `setComposeContentCaptureDisabled`, and `KEY_COMPOSE_CONTENT_CAPTURE_DISABLED = "compose_content_capture_disabled"`.
- `app/src/main/java/com/example/backup/domain/BackupModels.kt:175-179`: classified `"compose_content_capture_disabled"` as `BackupPrefClassification.Excluded`.
- `app/src/main/java/com/example/WorkoutFitnessApplication.kt:7-8,31,76-84`: added `applyContentCapturePolicy()` right after `DefaultAppContainer(this)` setting `ContentCaptureManager.isEnabled = !container.appSettings.composeContentCaptureDisabled.value` under `@OptIn(ExperimentalComposeUiApi::class)` and `try/catch`.
- `app/src/main/res/values/strings.xml:1061-1062` & `app/src/main/java/com/example/settings/ui/DiagnosticsScreen.kt:933-936,1372-1402`: added English-only `diagnostics_content_capture_title` / `diagnostics_content_capture_help` and `diagnostics_content_capture_switch` (`>= 48.dp` target) inside `diagnostics_glass_tier_card`.
- `app/build.gradle.kts:93-100`: added opt-in `composeCompiler` reports/metrics gated on `-PcomposeReports=true` (`org.jetbrains.kotlin.plugin.compose` `2.2.10` -> `app/build/compose_reports/`).
- Added tests `AppVisualThemeBackupTest.contentCapturePrefExcluded` and `DiagnosticsScreenTest.contentCaptureSwitchToggles`.
- Verified: `compile_applet` succeeded; `:app:compileReleaseLikeKotlin -PcomposeReports=true` emitted `app-classes.txt`, `app-composables.csv`, `app-composables.txt` into `app/build/compose_reports/`; targeted tests `55/55` passed (`ContentCaptureSettingTest` `4`, `AppVisualThemeBackupTest` `8`, `AppVisualThemeSettingsTest` `18`, `DiagnosticsScreenTest` `20`, `ArabicStringsParityTest` `5`); full `:app:testDebugUnitTest` (offline SDK 36) `336` suites, `2117` tests, `2117` passed, `0` failed, `0` errors, `0` skipped; on-device frame/tab-switch timings cannot be measured here (`NO_GIT_REPO`).

## Phase 55 Step 0 — Read-Only Performance Investigation (Why Tab Switches & App Feel Slow)
Investigated (read-only; 0 code, test, resource, or Gradle files edited)
- **Navigation & frame cost (`MainScreen.kt`, `MainBottomBar.kt`, `navigation-compose-2.8.9` / `navigation-runtime-2.8.9`):** All 4 bottom tabs (`Diary`, `Foods`, `Workouts`, `Progress`) use `EnterTransition.None`/`ExitTransition.None` (`MainScreen.kt:396-399,598-601,896-899,991-994`) and `saveState = true`/`restoreState = true` (`MainBottomBar.kt:172-178`). Bytecode (`NavController.popEntryFromBackStack`, `NavHostKt.NavHost`) confirms ViewModels stay alive in `NavControllerViewModel`, but `AnimatedContent` + `SaveableStateHolder` unmounts the outgoing tab's Compose composition/slot table on every switch, forcing full fresh composition, measure, layout, and draw (`60-76 ms` `Choreographer$FrameHandler` frame). Glass is zero-cost when OFF (`MainScreen.kt:322,358,1256-1301`).
- **Content Capture (`ui-release-runtime.jar`):** `AndroidContentCaptureManager.onStart` calls `AndroidComposeView_androidKt.getContentCaptureSessionCompat` which unconditionally sets `IMPORTANT_FOR_CONTENT_CAPTURE_YES`; `onSemanticsChange$ui_release` posts `contentCaptureChangeChecker$lambda$0` (`measureAndLayout` + full semantics tree traversal + diff), explaining the `35-43 ms` main-thread `AndroidContentCaptureManager$$ExternalSyntheticLambda0` handler message on heavy `Workouts`/`Progress` switches.
- **Per-tab work (`DiaryScreen.kt`/`DiaryViewModel.kt`, `FoodsScreen.kt`/`FoodsViewModel.kt`, `WorkoutsScreen.kt`/`WorkoutsViewModel.kt`, `ProgressScreen.kt`/`ProgressViewModel.kt`, `FilamentMuscleRenderer.kt`, `BodyMapFigure.kt`, `PinnedLocaleFormatters.kt`):** Non-lazy `Column.verticalScroll` in `DiaryScreen.kt:519` and `ProgressScreen.kt:168`; `WhileSubscribed(5000)` restarts across `DiaryViewModel`, `FoodsViewModel`, `ProgressViewModel`, `ProgressWeightCardViewModel`, `ProgressBodyMeasurementsCardViewModel`; main-thread `combine`/JSON/formatter allocations; `SurfaceView` + `SwapChain` creation & synchronous `eng.destroySwapChain` + `eng.flushAndWait()` on 3D tab entry/exit (`FilamentMuscleRenderer.kt:875-876,941,958-959`); discarded `ThumbnailCache` (`WorkoutsScreen.kt:151`) and main-thread JSON parse (`BodyMapFigure.kt:70-80`).
- **Build & startup (`app/build.gradle.kts`, `AndroidManifest.xml`, `WorkoutFitnessApplication.kt`, `AppSettings.kt`, `assets/`):** Both `release` (`:42-50`) and `releaseLike` (`:54-61`) set `isMinifyEnabled = false` with empty `app/proguard-rules.pro` and no Baseline Profile (`androidx.profileinstaller`) or `<profileable android:shell="true"/>` (`AndroidManifest.xml:40-47`). Cold start synchronously initializes 4 Room DBs via `nutritionSyncCoordinator.start()`/`hydrationSyncCoordinator.start()`, `SharedPreferences`, and `reminderScheduler.rescheduleAll()` (`WorkoutFitnessApplication.kt:30-45`). Bundled assets total `7.7M` (`exercises/` `7.4M`). Ranked Q1–Q10 mitigation table + phone verification steps delivered; `NO_GIT_REPO`.

## Phase 53F — Per-Export PDF Language Selection
Added
- `app/src/test/java/com/example/export/domain/PdfLanguageChoiceTest.kt`: 4 Robolectric tests (`en button exports english`, `ar button exports arabic`, `null language keeps old behavior`, `ar falls back when fonts missing`) verifying `PendingExportRequest.pdfLanguage` overrides `pdfStringProvider` language/direction, `null` preserves prior behavior, and missing Arabic fonts still fall back to English.
- `app/src/main/res/values/strings.xml:971-972` & `app/src/main/res/values-ar/strings.xml:868-869`: added `export_action_create_pdf_en` (`"Create PDF in English"` / `"إنشاء PDF بالإنجليزية"`) and `export_action_create_pdf_ar` (`"Create PDF in Arabic"` / `"إنشاء PDF بالعربية"`).

Changed
- `app/src/main/java/com/example/export/domain/ExportModels.kt:95`: added `val pdfLanguage: PdfLanguage? = null` to `PendingExportRequest`.
- `app/src/main/java/com/example/export/domain/ExportDataGatherer.kt:79-80,495-533`: added optional `arabicObservationTextResolver` and `arabicPdfStringProvider`; branched `exportPdfReport` on `request.pdfLanguage` (`AR`, `EN`, `null`), preserving English fallback + `Log.w` when `PdfArabicFonts` cannot load.
- `app/src/main/java/com/example/di/AppContainer.kt:274-281`: wired explicit `PdfLanguage.AR` `AndroidPdfObservationTextResolver` and `AndroidPdfStringProvider` into `ExportDataGatherer`.
- `app/src/main/java/com/example/export/ui/ExportViewModel.kt:84-95,126-142,243-280`: removed `showPdfEnglishOnlyNote` state/collector/helper and added `pdfLanguage: PdfLanguage? = null` to `prepareExport` (non-persisted, PDF-only).
- `app/src/main/java/com/example/export/ui/ExportScreen.kt:129-134,151,865-891`: added `onExportPdf` callback and replaced single `export_pdf_button` + note with two full-width stacked buttons (`export_pdf_en_button`, `export_pdf_ar_button`, `heightIn(min = MinTouchTarget)`).
- `app/src/main/java/com/example/settings/ui/SettingsScreen.kt:1512-1518`: removed `settings_row_arabic_pdf` / `settings_arabic_pdf_switch` row and duplicate divider.
- `app/src/main/java/com/example/settings/data/AppSettings.kt:242`: kept `arabicPdfEnabled` and `"arabic_pdf_enabled"` backup restore support with deprecation comment.
- `app/src/main/res/values/strings.xml` & `app/src/main/res/values-ar/strings.xml`: removed `export_action_create_pdf`, `export_pdf_english_only_note`, `developer_setting_arabic_pdf`, and `developer_setting_arabic_pdf_desc`.
- Updated `ArabicStringsParityTest.kt:125-131` (count threshold `>= 1361`, new PDF button keys), `ArabicPdfLocaleAndStringsTest.kt:131-132,216-217`, `ExportViewModelTest.kt:547-567` (replaced `showPdfEnglishOnlyNote` test with `preparePdfArCarriesArLanguage`), and `ExportScreenLayoutTest.kt:428-440,525-600` (`pdfButtonsStackedNoNote`).
- Verified: `compile_applet` succeeded; full `:app:testDebugUnitTest` (offline SDK 36) `335` suites, `2111` tests, `2111` passed, `0` failed, `0` errors, `0` skipped; actual PDF files/pixels on device not verified (`NO_GIT_REPO`).

## Phase 54A — Diagnostics TextureView Switch for 3D + Liquid Glass BLUR
Added
- `app/src/main/java/com/example/muscle3d/ui/Muscle3dViewType.kt` (`5` lines): `LocalMuscle3dUseTextureView = compositionLocalOf { false }`.
- `app/src/main/res/values/strings.xml:1058-1059` (`2` lines): English-only `diagnostics_3d_texture_view_title` and `diagnostics_3d_texture_view_help`.
- `app/src/test/java/com/example/ui/TextureViewGlassTest.kt` (`128` lines): Robolectric Compose test `textureViewEnablesBlurOn3dRoutes` verifying `TAG_GLASS_SOURCE_WRAPPER` and `TAG_GLASS_BACKDROP_LAYER` appear on `Workouts` and `Progress` when `LocalMuscle3dUseTextureView` is `true` and disappear when `false`, plus `textureViewSettingDefaultsFalse`.

Changed
- `app/src/main/java/com/example/settings/data/AppSettings.kt:310-312,911-921,1110`: added `muscle3dTextureViewEnabled` (default `false`), `setMuscle3dTextureViewEnabled`, and `KEY_MUSCLE_3D_TEXTURE_VIEW = "muscle_3d_texture_view"`.
- `app/src/main/java/com/example/backup/domain/BackupModels.kt:170-174`: classified `"muscle_3d_texture_view"` as `BackupPrefClassification.Excluded`.
- `app/src/main/java/com/example/settings/ui/DiagnosticsScreen.kt:929-932,1342-1372`: added `diagnostics_3d_texture_view_switch` (`48.dp` minimum target) inside `diagnostics_glass_tier_card`.
- `app/src/main/java/com/example/ui/MainScreen.kt:323,361,1220,1254-1260`: collected `muscle3dUseTextureView`, provided `LocalMuscle3dUseTextureView` around `MainShell`, and passed `surfaceViewRoutes = if (useTextureView) emptySet() else SURFACE_VIEW_ROUTES` to `glassTierForRoute`.
- `app/src/main/java/com/example/muscle3d/ui/FilamentMuscleRenderer.kt`: in `Render` (`:341-449`), switches between `SurfaceView` and `TextureView` keyed by `key(viewportView)`; in `FilamentMuscleSession` (`:503,514,742,774,853,863-866,927-984,1104`), branches `UiHelper.attachTo(SurfaceView/TextureView)`, runs `eng.flushAndWait()` before `createSwapChain` on `TextureView` resize/window change, documents accepted `UiHelper.detach()` `Surface` GC behavior with explicit `destroySwapChain` + `flushAndWait`, and logs `view=TextureView|SurfaceView` in `Muscle3dPerf`.
- Added unit/Robolectric tests in `AppVisualThemeBackupTest.kt:95-100`, `GlassTierResolverTest.kt:203-209`, and `DiagnosticsScreenTest.kt:480-504`.
- Verified: `compile_applet` succeeded; full `:app:testDebugUnitTest` (offline SDK 36) `334` suites, `2106` tests, `2106` passed, `0` failed, `0` errors, `0` skipped; pixels, frame rate, and flicker unverified in headless container; `NO_GIT_REPO`.

## Phase 54 Step 0 — TextureView Feasibility & Design Report for 3D + Liquid Glass BLUR (Plan Only, 0 Code Changes)
Investigated (read-only)
- Inventoried all `SurfaceView`, `TextureView`, and `AndroidView` sites in `app/src/main/java/`: single Filament `SurfaceView` (`FilamentMuscleRenderer.kt:339-347`) gated by `ResumedOnly3dViewportHost` (`Muscle3dViewport.kt:164-239`) and hosted on `WorkoutsScreen.kt:1506`, `ProgressVolumeComponents.kt:231`, `ExerciseMusclesFigure.kt:399`, and `Muscle3dLabScreen.kt:476,534`; plus `VideoMediaDisplay.kt:131-169` (`TextureView`), `ExerciseDetailScreen.kt:1202-1226` (`ImageView` GIF), and `CameraBarcodePreview.kt:80-89,201-206` (CameraX `PreviewView.ImplementationMode.COMPATIBLE`, `hideBottomBar == true`).
- Inspected `filament-android-1.70.2-runtime.jar` (`UiHelper`, `UiHelper$TextureViewHandler`, `UiHelper$SurfaceHolderHandler`, `DisplayHelper`, `SwapChain`): confirmed `UiHelper.attachTo(TextureView)` exists, honors `isOpaque()` (default `true`), differs from `SurfaceHolderHandler` by firing `onNativeWindowChanged` on every `onSurfaceTextureSizeChanged`, and leaves `mSurface` release to GC finalizer when `detach()` removes the listener before window destruction.
- Inspected Compose `ui-release` & `ui-graphics-release` (`GraphicsLayerV29`, `AndroidViewHolder$layoutNode$1$coreModifier$2`, `AndroidViewsHandler.drawView`): confirmed `GlassBackdrop.kt` (`glassSource` + `glassBackdropEffect`) records into a `RenderNode`'s `RecordingCanvas`, where `TextureView` renders as a HWUI `TextureLayer` rather than a SurfaceFlinger hole.
- Documented Q1–Q8 design plan for a reversible Diagnostics switch (`muscle_3d_texture_view`, default `false`, `BackupModels` `Excluded`, `diagnostics_*` strings, `key(useTextureView)` recreation while retaining `Muscle3dEngineHolder`) and phone verification checklist for unverified runtime GPU/frame-time/pixel behavior. Zero production or test files modified (`NO_GIT_REPO`).

## Phase 53E — Place Arabic Favorites Strings (Resources + Parity Test Only, 0 Production Code Lines)
Added
- `app/src/main/res/values-ar/favorites_strings.xml`: copied byte-for-byte from attachment (`public/assets/aistudio/favorites_strings_2e74ebdb.xml`, `560` bytes, `sha256` `2e74ebdb57fcc11c188184a5126b836c4a6443f9a920eb07879c8ae53d6c8dff`, `cmp -s` `BYTE_IDENTICAL`). Contains the 5 keys (`foods_favorites_filter_chip`, `foods_favorites_empty_title`, `foods_favorites_empty_subtitle`, `action_add_favorite`, `action_remove_favorite`), confirmed present in `app/src/main/res/values/strings.xml:2212-2216` and absent from all other `values-ar/` files.

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: removed `pendingPhase52BKeys` and its `skipReasonFor` waiver branch, and registered `"values-ar/favorites_strings.xml"` in the explicit `values-ar/` lists inside `arabicXmlWellFormedAndEscapingValid()`, `arabicKeysExistInEnglishAndRespectSkipList()` (with `assertEquals(5, favoritesStringsList.size)`, an `allowedFavoritesKeys` allowlist check, and `allSeen` duplicate check), and `arabicStringPlaceholdersAndFormattingMatch()`.
- Verified (offline SDK 36 `JAVA_TOOL_OPTIONS`): `ArabicStringsParityTest` `5/5`, `FavoritesLayoutTest` `5/5`, `FavoritesViewModelTest` `6/6` (`16/16` passed, `0` failed, `0` errors, `0` skipped); `compile_applet` succeeded with zero duplicate-resource errors (`mergeDebugResources` + `processDebugResources`); `0` production Kotlin code lines modified; no `.git` repository (`NO_GIT_REPO`).

## Phase 53D — Unified Robolectric SDK 36 Across Entire Test Suite (Tests Only, 0 Production Lines)
Added
- `app/src/test/resources/robolectric.properties`: single line `sdk=36` (did not previously exist) so the 5 Robolectric classes without an explicit `@Config(sdk = ...)` explicitly resolve to SDK 36 (`targetSdk = 36` in `app/build.gradle.kts:16`).

Changed
- Switched all `55` test files with `@Config(sdk = [33], ...)` to `sdk = [36]` while preserving all other `@Config` arguments (`application = Application::class`, `manifest = Config.NONE`, `qualifiers`); confirmed zero remaining `sdk = [33]` annotations in `app/src/test/`.
- Left `app/build.gradle.kts` (`targetSdk = 36`, `forkEvery = 200`) and all test logic/assertions unchanged.
- Verified with offline SDK-36 `JAVA_TOOL_OPTIONS` (`16-robolectric-13921718-i7`):
  - Shared-JVM 15-class group: `80/80` passed (`0` failures, `0` errors, `0` skipped; `LocaleWrapRobolectricTest` `1/1`, `DiagnosticsScreenTest` `18/18`, zero `FileSystemAlreadyExistsException` or `UnsatisfiedLinkError`).
  - Full `:app:testDebugUnitTest` single invocation: `2m 59s`, `BUILD SUCCESSFUL`; `2101` total (`2101` passed, `0` failed, `0` errors, `0` skipped across `333` test XML suites); `compile_applet` not re-run (0 production lines changed); no `.git` repository.

## Phase 53C — Stale User-DB Version Assertion & Long Test Names (Tests Only, 0 Production Lines)
Changed
- `app/src/test/java/com/example/hydration/HydrationBackupAndMigrationTest.kt`: replaced stale `assertEquals(7, version)` (`:106`) with `readLatestSchemaFixture("com.example.diary.data.UserDatabase").first` (added helper matching `BackupRoundTripTest.kt:1156-1166`); kept source archive `assertEquals(6, summary.userDbVersion)` (`:153`); renamed the 3 tests to `v6 to latest migration keeps user data`, `v6 fitbak restores and migrates`, and `water log dao queries`.
- Mechanically renamed all 30 test methods `> 40` chars across all 15 Robolectric disk/DB/backup/file test classes to `<= 40` chars (no logic or assertion changes):
  - `HydrationBackupAndMigrationTest.kt` (3), `BodyMeasurementBackupAndMigrationTest.kt` (2), `BackupRoundTripTest.kt` (2), `BackupZipCodecAndValidationTest.kt` (2), `BackupRestoreScreenLayoutTest.kt` (1), `SafetyStorageAndBackupTest.kt` (7), `CustomFoodMigrationTest.kt` (2), `ExerciseDatabaseFileUpgradeTest.kt` (1), `HealthConnectHydrationSyncDatabaseAndBackupExclusionTest.kt` (3), `HealthConnectSyncDatabaseAndBackupExclusionTest.kt` (1), `UserDatabaseMigrationTest.kt` (1), `UserDatabaseMigration2To3Test.kt` (1), `BundledBackupTest.kt` (1), `CustomDbMig4To5Test.kt` (1), `RecipeBackupTest.kt` (2).
- Part 2 stale-version sweep: only `HydrationBackupAndMigrationTest.kt:106` was `STALE`; left `SOURCE-FIXTURE`, `CUSTOMFOODDB`, and current-v8 assertions in `FavoritesMigrationBackupTest.kt:116,148,173` untouched.
- Verified standalone per class (0 failures, 0 errors, 0 skipped): all 16 classes passed (`74/74` total); `compile_applet` not re-run (0 production lines changed); no `.git` repository.

## Phase 53B — Heart for Favorites, Play Icon for "Start a routine"
Added
- `app/src/main/res/drawable/ic_favorite.xml`, `ic_favorite_border.xml`, `ic_play_arrow.xml`: `24dp` / viewport `24` vector drawables with `#FFFFFFFF` fill matching `ic_star_outline.xml`.

Changed
- `app/src/main/java/com/example/foods/ui/FoodsScreen.kt` (`:323, :640, :891, :1192`) and `app/src/main/java/com/example/foods/ui/FoodDetailScreen.kt` (`:215`): replaced `ic_star` with `ic_favorite` and `ic_star_outline` with `ic_favorite_border`. Tint rules, `48.dp` touch target, and test tags (`food_favorite_star_*`, `foods_favorites_chip`) are unchanged.
- `app/src/main/java/com/example/ui/QuickAddSheet.kt:236`: switched `START_ROUTINE` `iconRes` from `R.drawable.ic_star` to `R.drawable.ic_play_arrow`.
- `app/src/main/res/values/strings.xml:2214`: updated `foods_favorites_empty_subtitle` to `"Tap the heart on any food to save it here."` (`values-ar/` untouched; `action_add_favorite` / `action_remove_favorite` unchanged).
- `DayReportScreen.kt:524` (`R.drawable.ic_star`) and `ic_star.xml` kept untouched.

Removed
- `app/src/main/res/drawable/ic_star_outline.xml`: deleted after grep confirmed zero references remaining in `app/src/`.
- Verified: `compile_applet` succeeded (vector XMLs parsed/compiled; visual preview not rendered in this headless container); `FavoritesLayoutTest` `5/5`, `FavoritesViewModelTest` `6/6`, `ArabicStringsParityTest` `5/5`, `WeightLogLayoutTest` `8/8`, `LandscapeFoodsAndDialogsTest` `2/2` standalone, `QuickAddAndBottomNavTest` `8/8` standalone (`34/34` pass); production changes `34` lines (`<= 60`); no `.git` repository.

## Phase 53A — Arabic PDF Defaults to ON
Changed
- `app/src/main/java/com/example/settings/data/AppSettings.kt:669`: changed default of `KEY_ARABIC_PDF_ENABLED` from `false` to `true`. No migration added; a saved `false` stays `false`, and `BackupModels.kt:120` classification is unchanged.
- `app/src/main/java/com/example/export/domain/PdfLocaleResolver.kt:17`: updated KDoc to note `(default ON)`.
- Left `app/src/main/java/com/example/export/domain/AndroidPdfObservationTextResolver.kt:16` unchanged because both production call sites (`AppContainer.kt:256-259, 264-267`) and all test call sites (`ArabicPdfRenderingFallbackTest.kt:147, 180, 182, 256, 258`) pass `resolvePdfLanguage` explicitly.
- Strings untouched (`developer_setting_arabic_pdf_desc` in `values/strings.xml:1865` and `values-ar/strings.xml:1632` do not say "default off").
- `app/src/test/java/com/example/settings/data/AppVisualThemeSettingsTest.kt`: updated `defaultArabicPdfEnabledIsFalse` -> `defaultArabicPdfEnabledIsTrue` (`:189-192`) and `olderBackupDefaultsToArabicPdfDisabled` -> `olderBackupDefaultsToArabicPdfEnabled` (`:210-216`) to assert `true`.

Added
- `app/src/test/java/com/example/settings/data/ArabicPdfDefaultTest.kt`: 4 unit tests (class `20` chars, methods `<= 31` chars) verifying fresh-install default `true`, saved `false` stays `false`, Arabic app + default setting gives `PdfLanguage.AR`, and English app gives `PdfLanguage.EN` (`4/4` pass).
- Verified: `compile_applet` succeeded; `ArabicPdfDefaultTest` `4/4`, `AppVisualThemeSettingsTest` `18/18`, `ArabicPdfLocaleAndStringsTest` `5/5`, `ArabicPdfRenderingFallbackTest` `4/4`, `AppVisualThemeBackupTest` `6/6`, `ExportViewModelTest` `7/7` (`44/44` pass); production diff `2` lines (`<= 40`); no `.git` repository.

## Phase 52B-2 — Favorite Foods: Part 2 (UI)
Added
- `app/src/main/res/drawable/ic_star_outline.xml`: outline star vector matching `ic_star.xml` (`24dp` viewport, tintable `#FFFFFFFF`).
- `app/src/main/res/values/strings.xml`: 5 English-only strings (`foods_favorites_filter_chip`, `foods_favorites_empty_title`, `foods_favorites_empty_subtitle`, `action_add_favorite`, `action_remove_favorite`); Arabic deferred via `pendingPhase52BKeys` in `ArabicStringsParityTest.kt`.
- `app/src/test/java/com/example/favorites/FavoritesViewModelTest.kt`: 6 unit tests covering toggle ordering, source filter, search filter, last-favorite auto-reset, deleted custom food removal, and `FoodDetailViewModel` favorite toggle (`6/6` pass).
- `app/src/test/java/com/example/favorites/FavoritesLayoutTest.kt`: 5 Robolectric Compose tests covering `48.dp` star target in RTL `2x`, star tap not selecting row, chip hidden when empty, empty card when filtered out, and `FoodDetailScreen` star target next to food name (`5/5` pass).

Changed
- `app/src/main/java/com/example/foods/ui/FoodsViewModel.kt`: added `favoritesOnly` (declared before `init` so the empty-ids collector cannot observe it uninitialized), `favoriteFoodIds`, `matchesSourceFilter`, `favoriteFoods` (ordered `created_at DESC`, missing IDs omitted, filtered by source filter), `toggleFavorite`, `toggleFavoritesOnly`, and included `favoriteFoods` IDs in `supplementFoodIds`.
- `app/src/main/java/com/example/foods/ui/FoodDetailViewModel.kt`: added `isFavorite` to `FoodDetailUiState` and `toggleFavorite()`.
- `app/src/main/java/com/example/foods/ui/FoodsScreen.kt`: added `FoodsFilterBar` (`FlowRow` with `FoodsSourceFilterBox` + single `"Favorites"` `FilterChip` `foods_favorites_chip` shown only when `favoriteFoodIds.isNotEmpty()`), `favoritesOnly` branch in portrait and landscape with `EmptyStateCard` (`foods_favorites_empty_card`), and `FavoriteStarIconButton` (`minimumInteractiveComponentSize().size(MinTouchTarget)`, `24.dp` icon, `food_favorite_star_$foodId`) on both `FoodCardItem` and `RecentFrequentFoodCardItem` (`MyFoodItemCard` and `RecipePickerDialog` untouched).
- `app/src/main/java/com/example/foods/ui/FoodDetailScreen.kt`: added `48.dp` star `IconButton` next to the food name inside the name card `Row` and moved `SAMPLE`/`CUSTOM` badges below into a `FlowRow`.
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: added `pendingPhase52BKeys` with the 5 new keys.
- Verified: `compile_applet` succeeded; `FavoritesViewModelTest` `6/6`, `FavoritesLayoutTest` `5/5`, `ArabicStringsParityTest` `5/5`, `FoodsRecentFrequentViewModelTest` `4/4` (`20/20` pass); no `.git` repository.

## Phase 52B-1 — Favorite Foods: Part 1 (Storage + Repository Only, No UI)
Added
- `app/src/main/java/com/example/favorites/data/FavoriteFoodEntity.kt`: `favorite_foods(food_id TEXT PRIMARY KEY, created_at INTEGER NOT NULL)` with no foreign keys so USDA and `"CUSTOM:"` IDs survive `food_reference.db` re-import and `.fitbak` restore.
- `app/src/main/java/com/example/favorites/data/FavoriteFoodDao.kt`: `insert` (`REPLACE`), `deleteById`, `observeFavoriteIds`, `observeFavoritesOrdered` (`ORDER BY created_at DESC, food_id ASC`), `isFavorite`, `existsSync`, `getAllOrderedSync`.
- `app/src/main/java/com/example/favorites/data/FavoritesRepository.kt`: `FavoritesRepository` interface, `Clock`-injectable `DefaultFavoritesRepository` (`toggleFavorite`, `removeFavorite`, `observeFavoriteIds`, `observeFavoritesOrdered`, `isFavorite`), and `NoOpFavoritesRepository`.
- `app/schemas/com.example.diary.data.UserDatabase/8.json`: exported Room v8 schema (`26212` bytes, `identityHash = "3470236a7b763c481f518e41d9687f50"`), re-saved via file tool so it is included in the change set.
- `app/src/test/java/com/example/favorites/FavoritesMigrationBackupTest.kt`: Robolectric SDK 33 tests (class `28` chars, methods `<= 34` chars) covering v7->v8 `AutoMigration` preserving `weight_entries`/`water_log`/`body_measurements`, v7 `.fitbak` restore -> v8 open, backup round-trip preserving favorite order + `favorite_foods` count, toggle twice removal, fake `Clock` `created_at DESC` ordering, separate USDA/`CUSTOM:` IDs, and custom-food delete pruning (`7/7` pass).

Changed
- `app/src/main/java/com/example/diary/data/UserDatabase.kt`: bumped `version = 7` -> `8`, added `FavoriteFoodEntity`, `AutoMigration(from = 7, to = 8)`, and `abstract fun favoriteFoodDao(): FavoriteFoodDao`.
- `app/src/main/java/com/example/backup/data/BackupRestoreEngine.kt:1624`: added `8 to "3470236a7b763c481f518e41d9687f50"` to `KNOWN_USER_DB_SCHEMA_HASHES`, keeping all v1–v7 historical hashes intact (`tableRowCounts` is dynamically queried from SQLite at `:1342,1375-1388`; no hard-coded list in `BackupModels`).
- `app/src/main/java/com/example/customfoods/data/CustomFoodsRepository.kt`: added optional `onFoodDeleted: suspend (String) -> Unit = {}` callback invoked in `deleteCustomFood` (also covers `RecipeRepository.deleteRecipe`, which delegates at `:378`).
- `app/src/main/java/com/example/di/AppContainer.kt`: exposed `favoritesRepository` (default `NoOpFavoritesRepository`, `DefaultFavoritesRepository` in `DefaultAppContainer`) and wired `onFoodDeleted = { favoritesRepository.removeFavorite(it) }` into `DefaultCustomFoodsRepository`.
- `app/src/main/java/com/example/foods/ui/FoodsViewModel.kt`, `app/src/main/java/com/example/foods/ui/FoodDetailViewModel.kt`, `app/src/main/java/com/example/di/AppViewModelProvider.kt`: added optional `favoritesRepository = NoOpFavoritesRepository` parameter and wired `app.container.favoritesRepository` (no UI changes).
- `app/src/test/java/com/example/backup/BackupRoundTripTest.kt:296`: replaced stale hard-coded `7` assertion with `readLatestSchemaFixture("com.example.diary.data.UserDatabase").first`.
- Verified: `compile_applet` succeeded; `FavoritesMigrationBackupTest` `7/7`, `BodyMeasurementBackupAndMigrationTest` `2/2`, `BackupZipCodecAndValidationTest` `14/14`, `BackupRoundTripTest` `19/19` (`42/42` pass); no `.git` repository.

## Phase 51C — Dates/Times Follow App Language (Not `Locale.getDefault()`)
Added
- `app/src/main/java/com/example/util/AppLocaleHolder.kt`: single source of truth (`object AppLocaleHolder`, `@Volatile var current: Locale = Locale.getDefault()`, `update(language, systemLocale)`) populated from `LocaleHelper.resolveLocale(language, systemLocale).effectiveLocale`.
- `app/src/test/java/com/example/util/AppLocaleHolderTest.kt`: 3 pure-JVM tests verifying `SYSTEM`/`ENGLISH`/`ARABIC` on Arabic and English OS locales, Arabic month + ASCII digits for `2026-12-19`, and `"Dec"` in English (`3/3` pass).
- `app/src/test/java/com/example/settings/ui/AppLanguageDateTimeSwitchTest.kt`: Robolectric SDK 33 test verifying `ENGLISH -> ARABIC -> ENGLISH` updates `DiaryUiState.formattedDate` and `formatLocalTime(context, 09:00)` without process restart while keeping ASCII digits and `ص` (`1/1` pass).

Changed
- `app/src/main/java/com/example/util/LocaleHelper.kt:103`: updates `AppLocaleHolder.current = resolution.effectiveLocale` inside `localized()`.
- `app/src/main/java/com/example/util/PinnedLocaleFormatters.kt:44,48,56`: replaced `Locale.getDefault()` defaults on `dateOfPattern`, `localizedDate`, and `localizedDateTime` with `AppLocaleHolder.current`; kept `DecimalStyle.STANDARD` / Latin digits unchanged.
- `app/src/main/java/com/example/hydration/ui/HydrationFormatting.kt:90` and `app/src/main/java/com/example/activityextras/domain/ActivityExtrasPresentation.kt:111,150`: switched default locale parameter from `Locale.getDefault()` to `AppLocaleHolder.current`.
- `app/src/main/java/com/example/settings/data/AppSettings.kt:340-347,924-931`: added optional `appContext: Context? = null` on `internal constructor`; `setAppLanguage` resolves `systemLocale` and calls `AppLocaleHolder.update(language, systemLocale)` before saving prefs and updating `_appLanguage.value`.
- `app/src/main/java/com/example/diary/ui/DiaryViewModel.kt:257-258`, `app/src/main/java/com/example/diary/ui/DayReportViewModel.kt:166-167`, `app/src/main/java/com/example/workoutlog/ui/WorkoutViewModel.kt:265-271`: combined `appSettings.appLanguage` into date-producing flows (chosen over storing `LocalDate` to keep diff minimal and `DiaryUiState.formattedDate` reactive).
- `app/src/main/java/com/example/settings/ui/RemindersSettingsCard.kt` and `app/src/main/java/com/example/settings/ui/SettingsScreen.kt:1375`: passed `appLanguage`, remembered `AppLocaleHolder.current`, forwarded `displayLocale` to all 6 `ReminderRow` calls, and defaulted `formatLocalTime` to `AppLocaleHolder.current`.
- Added `displayLocale` as a `remember` key in `WeightLogScreen.kt:77-83`, `ProgressBodyMeasurementsCard.kt:170-171`, `BodyMeasurementsScreen.kt:234-235`, `NutritionTrendScreen.kt:469-470`, and `BackupRestoreScreen.kt:399-401`.
- Remaining `Locale.getDefault()` in `app/src/main/java/` (fallbacks only): `AppSettings.kt:928` (no-`Context` JVM constructor), `Theme.kt:155` (null `LocalConfiguration` locale), `LocaleHelper.kt:148,151` (null `Configuration` locale), `AppLocaleHolder.kt:14` (initial value before first `localized()`/`update()`).
- Verified: `compile_applet` succeeded; combined 7-class run `27/28` (`AppLocaleHolderTest` `3/3`, `AppLanguageDateTimeSwitchTest` `1/1`, `LocaleHelperTest` `7/7`, `ArabicStringsParityTest` `5/5`, `DiaryCopyViewModelTest` `3/3`, `DiaryViewModelEnergyTest` `8/8`; `LocaleWrapRobolectricTest` hit `ZipFileSystemProvider` `FileSystemAlreadyExistsException` when sharing JVM fork with SDK-33 tests); `LocaleWrapRobolectricTest` passed `1/1` standalone; production diff ~`75` lines (`<= 300`); no `.git` repository.

## Phase 52A — Food Search: Plural/Singular Stemming & Token-AND Custom Food Search
Changed
- `app/src/main/java/com/example/foods/data/FoodsRepository.kt`: added `internal fun stemSearchToken(token: String)` (length >= 4, skips tokens containing digits, keeps original when resulting stem < 3 chars; handles trailing `oes`, `ies`, `ses`/`xes`/`ches`/`shes`, and single `s` excluding `ss`/`us`/`is`) and applied it in `buildFtsMatchQuery` before appending `*`, keeping existing sanitization and `AND`/`OR`/`NOT` filtering intact.
- `app/src/main/java/com/example/customfoods/data/CustomFoodDao.kt`: replaced substring `LIKE` `@Query` on `searchCustomFoods` with `@RawQuery(observedEntities = [CustomFoodEntity::class])` (`SimpleSQLiteQuery`) applying `stemSearchToken` to each whitespace-separated token and AND-ing `(name LIKE ? ESCAPE '\' OR category LIKE ? ESCAPE '\')` with escaped bound args, preserving `ORDER BY updated_at DESC` and blank-query fallback to `getAllCustomFoods()`.
- `app/src/test/java/com/example/foods/data/FoodsFtsQueryTest.kt`: added `testPluralStemmingMatchesRequiredWordsAndGuards` (`8/8` pass) covering `sweet potatoes`, `tomatoes`, `berries`, `strawberries`, `gases`, `boxes`, `peaches`, `dishes`, `eggs`, `oats`, `almonds`, unchanged `glass`/`hummus`/`rice`/`pies`/`iris`/`bus`, mixed case, numerics/symbols, and operator filtering.

Added
- `app/src/test/java/com/example/foods/data/FoodsFtsPluralSearchDatabaseTest.kt`: Robolectric SDK 33 in-memory `FoodDatabase` FTS4 test with real SR Legacy `168483` (`"Sweet potato, cooked, baked in skin, flesh, without salt"`) and Foundation `2346404` (`"Sweet potatoes, orange flesh, without skin, raw"`) confirming `"sweet potatoes cooked"`, `"sweet potato cooked"`, `"cooked sweet potatoes"`, and `"sweet potatoes"` all return `168483`, and `"sweet potato"` returns both (`2/2` pass).
- `app/src/test/java/com/example/customfoods/data/CustomFoodSearchDatabaseTest.kt`: Robolectric SDK 33 in-memory `CustomFoodDatabase` test verifying out-of-order token-AND, plural stemming, cross-column `name`/`category` matching, `%`/`_` LIKE escaping, blank query, and `updated_at DESC` order (`3/3` pass).
- Verified: `compile_applet` succeeded; 4 test classes `15/15` pass (`FoodsFtsQueryTest` `8/8`, `FoodsFtsPluralSearchDatabaseTest` `2/2`, `CustomFoodSearchDatabaseTest` `3/3`, `FoodSourceFilterDatabaseTest` `2/2`); production diff `51` net / `65` changed lines (`<= 120`); no `.git` repository.

## Phase 51B — Liquid Glass: No Backdrop on SurfaceView Routes
Changed
- `app/src/main/java/com/example/ui/glass/GlassTierResolver.kt`: added `SURFACE_VIEW_ROUTES` (`workouts`, `workouts_pick`, `workouts_pick_routine`, `progress`, `exercise` — all bar-visible routes hosting Filament `SurfaceView`, `TextureView`, or `AndroidView` surfaces; `muscle_3d_lab` and `barcode_scanner` already hide the bottom bar) and pure `glassTierForRoute(tier, route, surfaceViewRoutes)` downgrading `BLUR`/`REFRACT` to `STATIC` on matching exact, path-arg, or query-arg routes while leaving `null`, non-listed routes, and `STATIC`/`OFF` unchanged.
- `app/src/main/java/com/example/ui/MainScreen.kt`: inside `MainShell`, derives `effectiveTier = glassTierForRoute(glassTier, currentDestination?.route, SURFACE_VIEW_ROUTES)` before creating `GlassBackdropState`, and passes `effectiveTier` to `MainBottomBar` so no `glass_source_wrapper` or `glass_backdrop_layer` exists on `SURFACE_VIEW_ROUTES`.
- `app/src/test/java/com/example/ui/glass/GlassTierResolverTest.kt`: added 3 pure-JVM tests (`10/10` pass) covering `BLUR`/`REFRACT -> STATIC` on listed routes and args, `STATIC`/`OFF` unchanged, `null` and non-listed routes (incl. singular `workout/20500`) unchanged, and custom template entries.
- `app/src/test/java/com/example/ui/MainBottomBarGlassTierTest.kt`: updated `blurAndRefractTiers...` and added `surfaceViewRouteWithBlurOmitsBackdropTagsWhileDiaryKeepsThemAndNavWorks` (`7/7` pass) verifying both backdrop tags are absent on `Workouts`/`Progress` and present on `Diary`/`Foods` with working tab navigation both ways.
- Verified: `compile_applet` succeeded; 5 test classes `37/37` pass; production diff `42` lines (`<= 120`).

## Phase 50A — Liquid Glass Bottom Bar
### Part 3B-1 — Option B Backdrop + BLUR Tier (No AGSL, No Option C)
Added
- `app/src/main/java/com/example/ui/glass/GlassBackdropGeometry.kt`: pure vertical-mirror transform helper (`computeGlassBackdropMapping`, `GlassBackdropMapping`) mapping bar-local coordinates across the NavHost bottom edge (`gapPx` clamped `>= 0`, `usableStripHeightPx = min(barHeight, srcHeight - gap)`, `scaleY = -1f`, returns `null` for non-positive/non-finite sizes or full-cover gaps).
- `app/src/main/java/com/example/ui/glass/GlassBackdrop.kt`: `GlassBackdropState` (`rememberGraphicsLayer()`), `LiquidGlassBlurRadius = 20.dp`, `Modifier.glassSource(state)` (Rule C2: records NavHost once with no effect, tag `glass_source_wrapper`), `Modifier.glassBackdropEffect(state)` (`@RequiresApi(31)` isolated `BlurEffect` with `TileMode.Clamp` + `clip = true` on a bar-sized layer, `clipRect` + `withTransform` mirrored `drawLayer`), and once-per-process `Log.w` + session-disable fallback to `STATIC`.
- `app/src/test/java/com/example/ui/glass/GlassBackdropGeometryTest.kt`: 10 pure-JVM unit tests covering gap 0, gap 16dp, `barHeight > srcHeight`, negative gap, RTL/horizontal offsets, zero sizes, full-cover gap, and non-finite inputs.

Changed
- `app/src/main/java/com/example/ui/MainBottomBar.kt`: added optional `glassBackdropState: GlassBackdropState? = null`; when `glassTier >= BLUR` and backdrop is active, draws a sibling bar-sized `Box` (`tag = glass_backdrop_layer`) matching the `NavigationBar` tint rect behind `NavigationBar` so tint, rim, icons, labels, indicator, and FAB render crisp above it. `OFF`/`STATIC` remain unchanged with no extra node/layer.
- `app/src/main/java/com/example/ui/MainScreen.kt`: inside `MainShell` only, remembers `GlassBackdropState` only when `!isLandscapeCompact && !hideNavChrome && glassTier >= BLUR && !isGlassBackdropDisabledForSession()`, passes it to `MainBottomBar`, and appends `.glassSource(glassBackdropState)` to `navModifier`.
- `app/src/test/java/com/example/ui/MainBottomBarGlassTierTest.kt`: added 2 Robolectric SDK 33 native tests asserting `OFF`/`STATIC` omit both backdrop tags and `BLUR`/`REFRACT` expose both tags with bar-sized backdrop bounds while tab navigation still works (pixels/RenderEffect are not verified by Robolectric).
- Verified: `compile_applet` succeeded; `GlassTierResolverTest` (`7/7`), `GlassBackdropGeometryTest` (`10/10`), `MainBottomBarGlassTierTest` (`6/6`), `QuickAddAndBottomNavTest` (`8/8`), `LandscapeNavigationAndShellTest` (`7/7`), `ArabicStringsParityTest` (`5/5`) — total `43/43` pass.

### FIX3 — `body_meas_hc_switch` 48dp Tap Target Proof (Test File Only, No Production Changes)
Added
- `app/src/test/java/com/example/bodymeasurements/BodyMeasurementsLayoutTest.kt`: added `` `hc switch tap target is 48dp` `` rendering `BodyMeasurementsSyncCard(hcEnabled = false)` under Classic Dark, `320dp`, `Density(density = 1f, fontScale = 2.0f)`, RTL. Bounds: `left=252.0 top=106.0 right=304.0 bottom=138.0 width=52.0 height=32.0` (`root=(0,0)-(320,369)`). Off-node tap results via `onRoot().performTouchInput { click(...) }`: `a_left_7dp (245.0, 122.0) = false` (7dp outside the already-`52dp`-wide switch / 33dp from center), `b_top_7dp (278.0, 99.0) = true`, `c_bottom_7dp (278.0, 145.0) = true`.

Changed
- `app/src/test/java/com/example/bodymeasurements/BodyMeasurementsLayoutTest.kt:186-187`: because the real touch target is `52dp x 48dp` (wrapping in `Box(Modifier.minimumInteractiveComponentSize())` would keep the exact same `52dp x 48dp` bounds and would not make `a_left_7dp` fire), made no production change, replaced only the switch's `assertHeightIsAtLeast(48.dp)` / `assertWidthIsAtLeast(48.dp)` with a comment pointing to the new tap test (which asserts `bounds.width >= 48f`, `b_top_7dp == true`, `c_bottom_7dp == true`, and `a_left_7dp == false`), and kept all other 48dp assertions.
- Verified (SDK 33, no SDK 36 override): `BodyMeasurementsLayoutTest` `8/8` pass; full `com.example.bodymeasurements.*` package `39/39` pass across 7 classes.

### FIX2 — MAX_PATH Renames, Layout Diagnostics & Clipped-Window Test Fixes (Test Files Only)
Changed
- `app/src/test/java/com/example/healthconnect/hydration/HealthConnectHydrationSyncDatabaseAndBackupExclusionTest.kt:197`: renamed to `` `hydration sync db excluded from fitbak` `` (`4/4` pass, SDK 33).
- `app/src/test/java/com/example/healthconnect/nutrition/HealthConnectSyncDatabaseAndBackupExclusionTest.kt:126`: renamed to `` `nutrition sync db excluded from fitbak` `` (`2/2` pass, SDK 33).
- `app/src/test/java/com/example/safety/SafetyStorageAndBackupTest.kt:261,351`: renamed to `` `safety tags and mode survive backup round trip` `` and `` `filtered nutrient lookup keeps requested keys only` `` (`7/7` pass, SDK 33).
- `app/src/test/java/com/example/bodymeasurements/BodyMeasurementsLayoutTest.kt`: added `useUnmergedTree = true` for `progress_body_meas_item_BODY_FAT` (merged into clickable `Card` at `ProgressBodyMeasurementsCard.kt:181-187`) and `performScrollTo()` for `CLIPPED-BY-WINDOW` assertions in both manual-entry dialog tests (`BodyMeasurementsManualDialog.kt:175` `verticalScroll`), leaving test a) untouched (`6/7` pass, SDK 33).
- `app/src/test/java/com/example/progress/ui/ProgressMuscleTapFeedbackTest.kt:413-414`: added `performScrollTo()` before `assertIsDisplayed()` on `progress_2d_fallback_container` and `muscle_map_figure` (`CLIPPED-BY-WINDOW`: `t=551..763` > `470dp` root; `3/3` pass, SDK 36 offline).

Reported / Stopped (No Production Code Edits)
- `REAL DEFECT` in `BodyMeasurementsLayoutTest.screen renders Classic dark 320dp 2x font scale RTL with 48dp targets`: `body_meas_hc_switch` (`Node #55` at `(236, 248)-(288, 280)px`) measures `32.0.dp` tall inside the `470.0.dp` window because `BodyMeasurementsSyncCard.kt:119-125` (and `:150-156`) applies `.minimumInteractiveComponentSize()` before `.testTag("body_meas_hc_switch")`, attaching the tag to the inner `Switch` instead of the `48.dp` target wrapper.
- MAX_PATH audit: all 4 renamed tests are `< 240` chars with `C:\Users\ahmed\AppData\Local\Temp\` + 20-digit suffix (`139–161` chars simple name, `158–197` chars FQCN, `181–203` chars incl. `\data\databases\health_connect_sync.db-wal`). Audited `261` other `> 55`-char `@Test` methods across `53` classes referencing `BackupRestoreEngine`/Room/`getDatabasePath` (none renamed).

### FIX1 — Stale Test Assertions & SDK-36 Offline Diagnostic Run (No Production Changes)
Changed
- `app/src/test/java/com/example/bodymeasurements/BodyMeasurementBackupAndMigrationTest.kt`: replaced hard-coded `6` assertion at line `108` with `resolveCurrentUserDbVersion()` (reads `@Database(version = ...)` from `UserDatabase.kt` since `@Database` has `BINARY`/`CLASS` retention), added the same `PRAGMA user_version` assertion after v5 `.fitbak` restore, and fixed the stale manifest table key `"bundled_recipes"` -> `"bundled_recipe_log"` (matching `CustomFoodDatabase/5.json`) in `buildV5FitbakArchive()` (`2/2` pass).
- `app/src/test/java/com/example/bodymeasurements/BodyMeasurementAdoptAndExclusionTest.kt`: narrowed `architecture proof` check to allow `body_measurements` references in `export/` only for `BodyMeasurementsCsvExporter.kt`, `ExportDataGatherer.kt`, `ExportModels.kt`, and `ExportScreen.kt`, while keeping `diary`, `targets`, and `weight` forbidden (`6/6` pass).

Reported (No Edits)
- SDK-36 offline (`dependency.dir=.../16-robolectric-13921718-i7`): `BodyMeasurementsLayoutTest` (`0/7`), `HealthConnectHydrationSyncDatabaseAndBackupExclusionTest` (`0/4`), `HealthConnectSyncDatabaseAndBackupExclusionTest` (`0/2`), and `SafetyStorageAndBackupTest` (`0/7`) all declare `@Config(sdk = [33])` and fail locating the SDK-33 jar inside the SDK-36 dir; `ProgressMuscleTapFeedbackTest` (`@Config(sdk = [36])`) is `2/3` (`tappingRegionIn2dFallbackUpdatesSelectionSemanticsAndShowsDetailCard` fails at line `413`).
- Native SDK-33 run (without SDK-36 `dependency.dir`): `HealthConnectHydrationSyncDatabaseAndBackupExclusionTest` (`4/4`), `HealthConnectSyncDatabaseAndBackupExclusionTest` (`2/2`), `SafetyStorageAndBackupTest` (`7/7`), and `BodyMeasurementsLayoutTest` (`3/7`: `32.0.dp` vs `48.0.dp` height + 3 `not displayed` assertions).

### Part 3A — Arabic Placement, Tier Wiring, OFF/STATIC Bar & Diagnostics Force-Tier Override
Added
- `app/src/main/res/values-ar/liquid_glass_strings.xml`: placed attached Arabic strings verbatim (`4` `<string>` entries matching `values/strings.xml`, `750` bytes, `sha256: 26684647594c362f067874fcf1e4b21126cc1581b08d28c6b0758e41d90de6cd`).
- `app/src/test/java/com/example/ui/MainBottomBarGlassTierTest.kt`: added 4 Robolectric SDK 33 `@GraphicsMode(NATIVE)` Compose UI tests covering `OFF` across all 4 theme variants (exact tags & tab order), `STATIC` tags & `>= 48.dp` touch targets, Editorial `STATIC` `2.dp` `primary` indicator pixel verification, and Diagnostics force-tier selector persistence & `>= 48.dp` targets.

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: removed `pendingPhase50AKeys` and its `skipReasonFor(...)` rule, and wired `values-ar/liquid_glass_strings.xml` into XML well-formedness/escaping, key parity (`4` `liquid_glass_*` keys), duplicate-key, and placeholder parity checks.
- `app/src/main/java/com/example/ui/glass/GlassTierResolver.kt` & `GlassTierResolverTest.kt`: added `GlassForceTier` (`NONE`, `STATIC`, `BLUR`, `REFRACT`) and pure `applyForcedTier(..., thermalSevere: Boolean = false)` (switch OFF -> `OFF`; thermal severe -> `STATIC`; null -> `resolved`; otherwise clamped to SDK `33+ REFRACT`, `31..32 BLUR`, `<=30 STATIC`) plus pure-JVM boundary tests.
- `app/src/main/java/com/example/settings/data/AppSettings.kt`, `app/src/main/java/com/example/backup/domain/BackupModels.kt`, & `AppVisualThemeBackupTest.kt`: added `liquid_glass_force_tier` (`GlassForceTier.NONE` default) as an `Excluded` preference in `BackupPreferenceRegistry`.
- `app/src/main/java/com/example/ui/MainScreen.kt`: wired `AndroidGlassEnvironmentProvider` inside `if (liquidGlassBarEnabled)` with one `remember` provider, `DisposableEffect` registration/unregistration, `ON_RESUME` re-poll, `resolveGlassTier` + `applyForcedTier`, passing only `glassTier` down to `MainShell` -> `MainBottomBar` (zero overhead/listeners when OFF; `MainNavigationRail` and `hideNavChrome` untouched).
- `app/src/main/java/com/example/ui/MainBottomBar.kt`: added `glassTier: GlassTier = GlassTier.OFF`; kept `OFF` byte-for-byte in behavior with zero extra modifiers/allocations; for `STATIC` (also rendered for `BLUR`/`REFRACT` ahead of Part 3B) used `Color.Transparent`, `Spacing0` tonal elevation, `drawBehind` with `palette.effectiveTintColor` + `1.dp` top hairline `palette.rimHighlightColor`, `LiquidGlassTintPalette` item colors, and preserved Editorial `1.dp` top rule, `2.dp` `primary` indicator, FAB, `16.dp` crown, `8.dp` padding, window insets, and all tags.
- `app/src/main/res/values/strings.xml` & `app/src/main/java/com/example/settings/ui/DiagnosticsScreen.kt`: added English-only `diagnostics_glass_tier_*` strings (skipped by `"diagnostics_"` parity prefix) and developer `diagnostics_glass_tier_card` with 4 `>= 48.dp` `FilterChip` options.

### Part 2 — Settings UI & English Strings (No Arabic, No Bar Changes)
Added
- `app/src/main/java/com/example/settings/ui/LiquidGlassSettingsRows.kt`: added `LiquidGlassSettingsRows` inside `settings/ui/` using `appSwitchColors()`, `appSwitchThumbContent(...)`, `MinTouchTarget` (`48.dp`), `settings_row_liquid_glass_bar` / `settings_liquid_glass_bar_switch`, and `settings_row_liquid_glass_reduce_power_save` / `settings_liquid_glass_reduce_power_save_switch` (secondary switch disabled, row non-clickable, and title/helper colored `onSurfaceVariant` at `0.38f` alpha when primary switch is OFF).
- `app/src/test/java/com/example/settings/ui/SettingsLiquidGlassVmTest.kt`: added 2 pure-JVM tests verifying default `StateFlow` values and persistence through `DefaultAppSettings`.
- `app/src/test/java/com/example/settings/ui/LiquidGlassSettingsRowsTest.kt`: added 2 Robolectric SDK 33 Compose tests covering English LTR & Arabic RTL at `412 dp` and `fontScale = 1.3`, all four tags, `>= 48 dp` touch targets, disabled/non-clickable secondary state when primary is OFF, and interactive toggling.

Changed
- `app/src/main/res/values/strings.xml` & `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: added the 4 English keys (`liquid_glass_bar_title`, `liquid_glass_bar_help`, `liquid_glass_reduce_power_save_title`, `liquid_glass_reduce_power_save_help`) and registered them in `pendingPhase50AKeys` and `skipReasonFor(...)`; `values-ar/` left untouched.
- `app/src/main/java/com/example/settings/ui/SettingsViewModel.kt` & `app/src/main/java/com/example/settings/ui/SettingsScreen.kt`: exposed `liquidGlassBarEnabled` / `liquidGlassReduceOnPowerSave` flows and setters on `SettingsViewModel` and placed `LiquidGlassSettingsRows(...)` inside `settings_theme_card` between the muscle map look block and the language section. No bar, `MainBottomBar`, `MainScreen`, or Part 1 resolver/tint files changed.

### Part 1 — Settings, Backup Registry, Tier Resolver & Tint Tokens (No UI, No Strings)
Added
- `app/src/main/java/com/example/ui/glass/GlassTierResolver.kt`: added `GlassTier` (`OFF`, `STATIC`, `BLUR`, `REFRACT`), `GlassEnvironmentState`, pure `resolveGlassTier(...)` (thermal `>= PowerManager.THERMAL_STATUS_SEVERE` forces `STATIC` regardless of `reduceOnPowerSave`; power save forces `STATIC` when `reduceOnPowerSave` is true; SDK `33+ -> REFRACT`, `31..32 -> BLUR`, `<= 30 -> STATIC`), `GlassEnvironmentProvider` (`NoOpGlassEnvironmentProvider`), and `AndroidGlassEnvironmentProvider`.
- `app/src/main/java/com/example/ui/glass/LiquidGlassTint.kt`: added `LiquidGlassAlphaTokens` (`CLASSIC_LIGHT_TINT_ALPHA = 0.82f`, `CLASSIC_DARK_TINT_ALPHA = 0.88f`, `EDITORIAL_LIGHT_TINT_ALPHA = 0.78f`, `EDITORIAL_DARK_TINT_ALPHA = 0.78f`), `effectiveBlendedBackground(...)`, and `resolveLiquidGlassTintPalette(...)` (Classic Light selected icon/text uses `onPrimaryContainer`; hairline rim tokens shared across tiers).
- `app/src/test/java/com/example/ui/glass/GlassTierResolverTest.kt` & `LiquidGlassContrastTest.kt`: added pure-JVM tests for every SDK boundary (`26/30/31/32/33/36`), power save, thermal `0..6`, switch ON/OFF, and `>= 4.5:1` WCAG contrast against white/black blended backdrops across all 4 theme variants.

Changed
- `app/src/main/java/com/example/settings/data/AppSettings.kt` & `app/src/main/java/com/example/backup/domain/BackupModels.kt`: added `liquidGlassBarEnabled` (`liquid_glass_bar_enabled`, default `false`) and `liquidGlassReduceOnPowerSave` (`liquid_glass_reduce_on_power_save`, default `true`) as `Included` `BOOLEAN` entries in `BackupPreferenceRegistry`.
- `app/src/test/java/com/example/backup/AppVisualThemeBackupTest.kt` & `app/src/test/java/com/example/settings/data/AppVisualThemeSettingsTest.kt`: added backup registry and preference persistence tests for both liquid glass flags. No UI, strings, or `MainBottomBar` changes in Part 1.

## Phase 49C — Stage 3 Safety Notes
### Content Placement (15 Nutrients, 36 Ingredients)
Added
- `app/src/main/assets/reference/safety_notes.json`: placed Stage 3 English safety notes asset verbatim (`sha256: ec4bc0531ff0f3399fcf7487ec53fc59e65a2510e7997e264e9f439568bf2791`, 56,641 bytes) containing 15 nutrients (including `phosphorus` mapping to `phosphorus_mg`), 36 ingredients (adding `senna`, `saw_palmetto`, `horsetail`, `yohimbe`), and `pendingEntries` (sodium).
- `app/src/main/assets/reference/safety_notes_ar.json`: placed Stage 3 Arabic companion asset verbatim (`sha256: 3e6b891b2f0c31033332bd7c759079bf1e1ac641c39cdb24ad7619816c188443`, 70,011 bytes) matching the 15 nutrients and 36 ingredients with Arabic translations without Arabic-Indic digits.

Changed
- `app/src/test/java/com/example/safety/SafetyNotesParserAndAssetTest.kt`: updated nutrient count assertions from 14 to 15, ingredient counts from 32 to 36, verified `phosphorus` resolves to `phosphorus_mg` in nutrient catalog, and confirmed `sodium` remains the pending token. No engine, parser, or mapping code modified.

## Phase 48B — Hydration Health Connect Export
### Part 3 — Arabic Hydration Health Connect Strings Placement
Added
- `app/src/main/res/values-ar/hc_hydration_strings.xml`: placed attached Arabic Health Connect hydration strings verbatim (`27` `<string>` entries matching `values/strings.xml`, `3,980` bytes, `sha256: 9a995c11dbb3411505cfb7ce85a552c2011abfa71a19e5a479a058d3eceee337`).

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: removed `pendingPhase48BKeys` and its `skipReasonFor` rule, and wired `values-ar/hc_hydration_strings.xml` into XML well-formedness/escaping, key parity (`27` keys, `hc_hydration_*` or `health_connect_rationale_write_note`, duplicate check across all `values-ar/` files), and placeholder parity checks (`5/5` pass). No production Kotlin or English strings changed.

### Part 2 — Settings Hydration Export UI & Rationale Note (English Only)
Added
- `app/src/main/java/com/example/settings/ui/HydrationHealthConnectSection.kt`: added parallel Settings composable (`settings_hc_hydration_*` tags) mirroring `NutritionHealthConnectSection` with write toggle, switch help, permission-denied note, permission-removed banner (`Grant permission`), status/counts/last-export summary, responsive narrow/large-font stacking, `Sync now`, and `Remove exported records` confirmation dialog showing the also-off note only when `writeEnabled` is `true`.
- `app/src/test/java/com/example/settings/ui/SettingsHydrationSyncVmTest.kt`: added 11 unit tests covering toggle OFF/ON with permission checks, grant enabling & coordinator sync, denial note, permission-removed banner, `Remove exported records` disabling switch before deleting and snackbar mapping, and `APP_RESUME` sync only when enabled.
- `app/src/test/java/com/example/settings/ui/HydrationHealthConnectSectionLayoutTest.kt`: added 5 Robolectric SDK 33 Compose tests covering `412 dp` / `fontScale = 1.3` in English LTR & Arabic RTL, narrow-width `Sync now` stacking, `>= 48 dp` touch targets, and confirmation dialog also-off note visibility.

Changed
- `app/src/main/res/values/strings.xml` & `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: added 26 `hc_hydration_*` keys + `health_connect_rationale_write_note` (`27` keys total, English only) and registered all `27` keys in `pendingPhase48BKeys`; `values-ar/` left untouched.
- `app/src/main/java/com/example/settings/ui/SettingsViewModel.kt`, `SettingsScreen.kt`, & `AppViewModelProvider.kt`: wired `HydrationExportUiState`, `HydrationExportSnackbarResult`, `PendingHcRequest.HYDRATION`, `onSettingsResumed` `APP_RESUME` sync, snackbar host feedback, and `HydrationHealthConnectSection` directly below `NutritionHealthConnectSection` in `settings_data_card`.
- `app/src/main/java/com/example/healthconnect/ui/PermissionsRationaleActivity.kt`, `HealthConnectScreen.kt`, & `HealthConnectScreenLayoutTest.kt`: appended `health_connect_rationale_write_note` after existing rationale body text without altering existing rationale strings.

### Part 1 — Data Layer, Gateway & Sync Coordinator (No UI, No Strings)
Added
- `app/src/main/java/com/example/healthconnect/hydration/data/`: added `HydrationSyncEntity` (`hc_hydration_sync_state`), `HydrationSyncDao`, and `HydrationSyncRepository` (`DefaultHydrationSyncRepository`, `NoOpHydrationSyncRepository`).
- `app/schemas/com.example.healthconnect.nutrition.data.HealthConnectSyncDatabase/2.json`: Room exported v2 schema (`identityHash = 3a7817fa17fb22fd915fbfcc3ac142a6`, `sha256: c3e151da52463866531385d5779057a036ab032eb8773473aca5c03485c69900`), re-saved unchanged through file tools; confirmed only `1.json` existed prior and `health_connect_sync.db` remains excluded from `.fitbak` backups.
- `app/src/main/java/com/example/healthconnect/hydration/domain/`: added `HydrationSyncModels.kt`, `HydrationRecordMapper.kt` (`fit_water_<id>`, `loggedAt` when local date in `zoneId` equals `entry.date` else `12:00` local, `endTime = startTime + 1s`, zone rules offsets, SHA-256 content hash), `HydrationRecordHealthConnectAdapter.kt` (`Volume.milliliters`, `Metadata.manualEntry`), `HydrationSyncReconciler.kt` (30-day window, monotonic write-time version), and `HydrationSyncCoordinator.kt` (`DefaultHydrationSyncCoordinator`, `NoOpHydrationSyncCoordinator`, mutex/single-queued-run serialization, 500 ms debounce on `WaterLogRepository.observeFromDate`).
- `app/src/test/java/com/example/healthconnect/hydration/`: added `HydrationRecordMapperTest` (5/5), `HydrationSyncReconcilerTest` (4/4), `HydrationSyncCoordinatorTest` (8/8), and Robolectric SDK 33 `HealthConnectHydrationSyncDatabaseAndBackupExclusionTest` (4/4).

Changed
- `app/src/main/java/com/example/healthconnect/nutrition/data/HealthConnectSyncDatabase.kt`: bumped `version` `1 -> 2` with `AutoMigration(from = 1, to = 2)` and added `hydrationSyncDao()`; kept all existing Phase 26 `NutritionSync*` classes untouched.
- `app/src/main/java/com/example/hydration/data/WaterLogDao.kt` & `WaterLogRepository.kt`: added read-only `observeFromDate(minEpochDay)` query (`UserDatabase` schema unchanged); updated `FakeWaterLogDao` in `WaterLogRepositoryValidationTest.kt`.
- `app/src/main/java/com/example/healthconnect/domain/HealthConnectGateway.kt` & `RealHealthConnectGateway.kt`: added `hydrationWritePermission()`, `hasHydrationWritePermission()`, `writeHydrationRecords()`, `deleteHydrationByClientIds()`, and `deleteAllOwnHydrationRecords()` for `HydrationRecord::class`.
- `app/src/main/java/com/example/settings/data/AppSettings.kt` & `app/src/main/java/com/example/backup/domain/BackupModels.kt`: added `hcHydrationWriteEnabled` (`hc_hydration_write_enabled`, `Included` `BOOLEAN`) and `hcHydrationLastWriteMs` (`hc_hydration_last_write_ms`, `Excluded` device-local timestamp).
- `app/src/main/AndroidManifest.xml` & `app/src/test/java/com/example/scanner/MergedManifestPermissionTest.kt`: declared only `android.permission.health.WRITE_HYDRATION` (no `READ_HYDRATION`) and added it to `allowedPermissions`.
- `app/src/main/java/com/example/di/AppContainer.kt`, `WorkoutFitnessApplication.kt`, & `MainActivity.kt`: wired `hydrationSyncRepository` and `hydrationSyncCoordinator`, started coordinator on app launch, and requested `HydrationSyncTrigger.APP_RESUME` in `onResume()`. No UI or string resources modified in Part 1.

## Phase 47B — Weight Log CSV Export
### Arabic Export CSV Strings Placement (Phase 47A & 47B)
Added
- `app/src/main/res/values-ar/export_csv_strings.xml`: placed advisor-authored Arabic CSV export strings verbatim (`10` `export_csv_*` keys covering Phase 47A body measurements and Phase 47B weight log, `1,256` bytes, `sha256: 37d45ef83cce68ae9949c94ca47b6f472fb409d14a5dee370ffb918d833f9764`).

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: removed `pendingPhase47AKeys` and `pendingPhase47BKeys` and their `skipReasonFor` rules; wired `values-ar/export_csv_strings.xml` into XML well-formedness/escaping, key parity (exact count `10`, `export_csv_` prefix, duplicate check across all `values-ar/` files), and placeholder parity (`%1$d` with English `values/strings.xml`). Verified `ArabicStringsParityTest` (`5/5`), `WeightLogExportUiAndVmTest` (`4/4`), `BodyMeasurementsCsvExportTest` (`6/6`), and `compile_applet` succeeded. No Kotlin production code, English strings, database files, or other assets modified.

### Fix — Weight CSV Time Column Empty
Changed
- `app/src/main/java/com/example/export/domain/WeightLogCsvExporter.kt`: `formatRow` now always emits `""` for the `time` column (`weight_entries` has no time-of-day field; removed `createdAt`-to-time conversion, `TIME_FORMATTER`, `PinnedLocaleFormatters`, and `Instant`, keeping header and column count unchanged).
- `app/src/main/res/values/strings.xml`: updated `export_csv_weight_note` to `"Exports date, weight in kg and lb, and notes."` (remains in `pendingPhase47BKeys`).
- `app/src/test/java/com/example/export/domain/WeightLogCsvExportTest.kt` & `app/src/test/java/com/example/export/ui/WeightLogExportUiAndVmTest.kt`: updated expected rows to `2026-03-01,,80.50,177.47,,` and added a test confirming `createdAt` on a different day still produces an empty `time` (`8/8`, `4/4`, `6/6`, `5/5` pass; `compile_applet` succeeded).

### Weight Log CSV Export (Export Only, English Strings Only)
Added
- `app/src/main/java/com/example/export/domain/WeightLogCsvExporter.kt`: streams `weight_entries` (`WeightEntryRepository.getAllAscSync()`) ordered ascending by `date` through `CsvWriter` with `WEIGHT_LOG_HEADER` (`date,time,weight_kg,weight_lb,source,note`), UTF-8 BOM, CRLF line endings, 24-hour `HH:mm` time from `createdAt` (empty if `<= 0`), Latin ASCII 2-decimal `weight_kg` and `weight_lb` (`1 lb = 0.45359237 kg`), empty raw `source` (since `WeightEntryEntity` stores no source column), and OWASP formula-injection neutralization (`'=` / `'+'` / `'-'` / `'@'`) plus RFC 4180 quoting on `source`/`note`.
- `app/src/test/java/com/example/export/domain/WeightLogCsvExportTest.kt`: 7 pure-JVM tests verifying BOM/header/CRLF, `80.5 kg` formatting (`80.50,177.47`), lb round-trip within `0.01`, RFC 4180 multi-line/quoted notes, formula injection neutralization, inclusive date filtering & `ALL_TIME` bounds, Arabic locale Latin digits, and empty range header-only export.
- `app/src/test/java/com/example/export/ui/WeightLogExportUiAndVmTest.kt`: 4 Robolectric (`@Config(sdk = [33])`) ViewModel + Compose tests verifying `WEIGHT_LOG` availability/SAF export and `export_weight_log_card` layout/touch targets at `320dp` `fontScale = 2.0f`.

Changed
- `app/src/main/java/com/example/export/domain/ExportModels.kt`: added `ExportDatasetType.WEIGHT_LOG("weight_log")`, `weightEntryCount` / `earliestWeightDate` / `latestWeightDate` / `hasWeightEntries` on `ExportAvailability`, and `ExportCsvConstants.WEIGHT_LOG_HEADER`.
- `app/src/main/java/com/example/export/domain/ExportDataGatherer.kt`: wired `WEIGHT_LOG` into `resolveDatasetRange`, `checkAvailability`, and `export`.
- `app/src/main/java/com/example/export/ui/ExportViewModel.kt`: added `WEIGHT_LOG` support in `canExport` and `computeAllTimeDisplayRange`.
- `app/src/main/java/com/example/export/ui/ExportScreen.kt`: included `hasWeightEntries` in `hasAnyData` and added `export_weight_log_card` below Body measurements.
- `app/src/main/res/values/strings.xml` & `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: added 5 `export_csv_weight_*` English strings registered in `pendingPhase47BKeys` (`values-ar/` untouched). No Room/DAO/migration/permission/Health Connect or existing export layout changes.

## Nutrient Targets Screen Layout Fix
### Bug Fix — Nutrient Targets UI & Navigation Padding
Added
- `app/src/test/java/com/example/targets/ui/TargetsEnergyCardLayoutTest.kt`: Robolectric Compose test asserting the Energy card action link on 412dp screen width (standard and fontScale 1.3, LTR and Arabic RTL) renders on its own line taking at most 2 lines with no truncation, and asserting empty nutrient target and max fields show units in their labels.

Changed
- `app/src/main/java/com/example/targets/ui/TargetsScreen.kt`:
  - Energy card: changed read-only Energy row from horizontal Row to Column layout so the action link "Set in Profile and Energy" sits on its own line aligned start, fitting in at most 2 lines with `overflow = TextOverflow.Ellipsis`.
  - Header: eliminated ~300px blank space above "Nutrient Targets" by explicitly setting `contentWindowInsets = WindowInsets(0, 0, 0, 0)` on Scaffold and `windowInsets = WindowInsets(0, 0, 0, 0)` on TopAppBar, removing duplicate status-bar insets inherited from outer NavHost padding.
  - Tab row: confirmed existing `ScrollableTabRow` retained.
  - Nutrient card fields: when target or max values are empty, formatted their labels with the nutrient unit (`"Daily target (g)"`, `"Max threshold (g)"`) using existing string resource `R.string.format_label_with_unit`.
- `app/src/main/java/com/example/ui/MainBottomBar.kt`: added one-line horizontal padding `padding(horizontal = Spacing8)` to `NavigationBar` so the selected "Diary" pill does not touch the left screen edge.

## Phase 49B — Safety Notes Sourced Research & Content
### Stage 2 — Safety Notes Content Placement (14 Nutrients, 32 Ingredients)
Added
- `app/src/main/assets/reference/safety_notes.json`: placed Stage 2 asset verbatim (`sha256: 6af08bb35b267a36c0d5c77f9760f1d14c6b4ea708f0a669081400953d6ced8c`, 51,075 bytes) containing 14 nutrients (including `vitamin_e` mapping to `vitamin_e_mg`, `copper` mapping to `copper_mg`), 32 ingredients with sourced clinical summaries and advice bullets, and `pendingEntries` block.

Changed
- `app/src/test/java/com/example/safety/SafetyNotesParserAndAssetTest.kt`: updated asset tests to assert 14 nutrients and 32 ingredients; added assertions verifying https:// URLs on all sources, defined advice codes, global ID uniqueness, catalog resolution for `vitamin_e_mg` and `copper_mg`, non-inclusion of `pendingEntries` in active entries, and Arabic fallback to English when `safety_notes_ar.json` is absent. No Kotlin production code, database files, permissions, or other assets modified.

## Phase 49A — Nutrient & Supplement Safety Notes
### Part 1 — Asset, Tolerant Parser, Catalog Mapping & Tier Engine
Added
- `app/src/main/assets/reference/safety_notes.json`: copied advisor-authored safety notes JSON verbatim (`schemaVersion = 1`, `27,982` bytes, `sha256: a39876461b0773208f79c1472a16a1b696089a99cffafb79303a59c9d208b83a`).
- `app/src/main/java/com/example/safety/domain/SafetyModels.kt`, `SafetyCatalogMapping.kt`, `SafetyNotesParser.kt`: domain models with tolerant enum fallbacks (unknown organs -> `OTHER`, unknown evidence -> `INFO`, unknown advice codes ignored), 12-nutrient fallback mapping (`retinol_ug` isolated from `vitamin_a_ug`; optional JSON `catalogKey` preferred), and tolerant parser ignoring unknown top-level/nested fields and `pendingEntries`.
- `app/src/main/java/com/example/safety/domain/SafetyNotesEngine.kt`: pure evaluator resolving official `reference_values.json` ULs (adult `19-30` fallback when sex/age unset; never user custom max overrides), single-serving / meal / day-total tier math (`50%` Caution, `100%` High, `100%` day total), `supplement_only` filtering (`vitamin_b3_mg`, `magnesium_mg`), missing (`null`) value preservation, Condition Mode (`Caution -> High`, `conditionNote`, `potassium`/`protein` `INFO`), liver `watchSigns` gating, and pure `resolveDiaryEntryChip` API (Condition C3).
- `app/src/main/java/com/example/safety/data/SafetyNotesRepository.kt`: `DefaultSafetyNotesRepository` and `NoOpSafetyNotesRepository` loading localized `reference/safety_notes_ar.json` for `"ar"` with automatic fallback to `reference/safety_notes.json`.
- `app/src/test/java/com/example/safety/`: pure-JVM `SafetyNotesEngineTest` (8 tests) and Robolectric `SafetyNotesParserAndAssetTest` (4 tests).

Changed
- `app/src/main/java/com/example/di/AppContainer.kt`: added `safetyNotesRepository` (`NoOpSafetyNotesRepository` default; lazy `DefaultSafetyNotesRepository` in `DefaultAppContainer`). No DB migration, permissions, or UI changes in Part 1.

### Part 2 — Ingredient Tag Storage, Condition Mode Setting & Filtered Queries
Added
- `app/src/main/java/com/example/customfoods/data/CustomFoodSafetyTagEntity.kt`: added `custom_food_safety_tags` (`food_id TEXT`, `tag_id TEXT`, `PRIMARY KEY(food_id, tag_id)`, `FOREIGN KEY(food_id) REFERENCES custom_foods(id) ON DELETE CASCADE`, `index_custom_food_safety_tags_food_id`).
- `app/schemas/com.example.customfoods.data.CustomFoodDatabase/6.json`: exported Room v6 schema (`identityHash = cc292e6d73dbbfd39290006cbd773d5c`) and re-saved unchanged through file tools; verified via `diff -u` and test against `5.json` that all 6 pre-existing tables are identical and only `custom_food_safety_tags` and its index were added.
- `app/src/test/java/com/example/safety/SafetySchemaAndRegistryTest.kt` (4 pure-JVM tests) and `SafetyStorageAndBackupTest.kt` (7 Robolectric `@Config(sdk = [33])` tests) covering `5 -> 6` migration, cascade delete, `v5` `.fitbak` restore, round-trip backup of tags + `safety_condition_mode`, registry check, and filtered nutrient/tag repository queries.

Changed
- `app/src/main/java/com/example/customfoods/data/CustomFoodDatabase.kt` & `CustomFoodDao.kt`: bumped `CustomFoodDatabase` `5 -> 6` via `AutoMigration(from = 5, to = 6)`, added safety-tag CRUD/batch queries (`observeSafetyTagIdsForFood`, `getSafetyTagIdsForFoodDirect`, `getSafetyTagsForFoodIds`, `insertSafetyTags`, `deleteSafetyTagsForFood`, `replaceSafetyTagsForFood`, `getSafetyTagCount`) and `getNutrientsForFoodIdsByKeys`.
- `app/src/main/java/com/example/foods/data/FoodDao.kt`, `FoodsRepository.kt`, `CustomFoodsRepository.kt`, `RoutingFoodsRepository.kt`: added parameterizable `getNutrientsForFoodIdsByKeys` (SQLite bind-limit safe chunking; missing/null rows remain absent) and safety-tag CRUD/batch methods with default interface implementations so existing fakes compile. Updated `FoodDao` test stubs in `CustomFoodScreensAndFlowTest`, `CustomFoodSupplementEditTest`, `RoutingFoodsRepositoryTest`, and `SupplementLoggingVmTest`.
- `app/src/main/java/com/example/settings/data/AppSettings.kt`, `BackupModels.kt`, `BackupRestoreEngine.kt`: added `safetyConditionMode` / `setSafetyConditionMode` (`safety_condition_mode`, default `false`, default interface implementation) registered as `Included` (`BOOLEAN`) in `BackupPreferenceRegistry`, and added `6 to "cc292e6d73dbbfd39290006cbd773d5c"` to `KNOWN_CUSTOM_FOOD_DB_SCHEMA_HASHES`. `UserDatabase`, existing tables, and permissions untouched; no UI in Part 2.

### Part 3 — UI Wiring & English Strings
Added
- `app/src/main/res/values/strings.xml`: 38 `safety_*` English chrome strings registered in `ArabicStringsParityTest.pendingPhase49AKeys` (zero medical claims hardcoded; explanations and advice text originate strictly from `safety_notes.json`).
- `app/src/main/java/com/example/safety/ui/SafetyNotesComponents.kt`: reusable M3 composables including `SafetyNotesSectionCard` (collapsible/non-collapsible, tier pill badges, scopes & organs, % limit formatting, summary, advice bullets, condition note, watch signs warning box, `runCatching` protected source links, and disclaimer text), `SafetyDiaryEntryChip` (compact non-blocking surface chip with `safety_diary_chip_content_desc`), and `SupplementIngredientPickerSection` ("Contains" searchable multi-select ingredient picker with 48dp touch targets and search query clear button).
- `app/src/test/java/com/example/safety/ui/`: `SafetyViewModelsTest.kt` (6 pure-JVM tests) covering CustomFoodForm, Settings, FoodDetail, Diary, and DayReport ViewModels, and `SafetyScreensUiTest.kt` (5 Robolectric tests under `@Config(sdk = [33])`, `LayoutDirection.Rtl`, `fontScale = 1.5f`, and `EDITORIAL`/`CLASSIC` themes) verifying all 5 screens.

Changed
- `app/src/main/java/com/example/customfoods/ui/CustomFoodScreen.kt` & `CustomFoodFormViewModel.kt`: added "Contains" ingredient picker under supplement form and preformed vitamin A limits helper note under `vitamin_a_ug`/`retinol_ug`; loads available ingredients from `safety_notes.json`, searches name/aliases, never auto-selects, and persists tags via `replaceSafetyTagsForFood`.
- `app/src/main/java/com/example/settings/ui/SettingsScreen.kt` & `SettingsViewModel.kt`: added "I have a kidney or liver condition" toggle row inside `settings_nutrient_targets_card` below `settings_row_nutrient_targets`.
- `app/src/main/java/com/example/foods/ui/FoodDetailScreen.kt` & `FoodDetailViewModel.kt`: added collapsible `SafetyNotesSectionCard` (starts collapsed) above source attribution footer when safety notes trigger for a food or supplement.
- `app/src/main/java/com/example/diary/ui/DiaryScreen.kt` & `DiaryViewModel.kt`: added non-blocking `SafetyDiaryEntryChip` under `servingSubtitle` for entries triggering Caution/High or risk ingredients (`LIVERTOX_A/B/C`).
- `app/src/main/java/com/example/diary/ui/DayReportScreen.kt` & `DayReportViewModel.kt`: added non-collapsible `SafetyNotesSectionCard` above category cards when day safety notes trigger.

### Part 4a — Arabic UI Strings Placement
Added
- `app/src/main/res/values-ar/safety_strings.xml`: copied advisor-authored Arabic safety strings verbatim (`38` `safety_*` keys, `3,491` bytes, `sha256: eaf14a8b74149e580f87995af2736b7ed3f922a9d4443607605cc86cf2a77536`).

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: removed `pendingPhase49AKeys` completely and wired `values-ar/safety_strings.xml` into XML well-formedness, key parity (`38` `safety_*` keys), duplicate-key, and placeholder/formatting checks. No database, permission, Kotlin production code, or `safety_notes.json` changes (`safety_notes_ar.json` deferred).

### Part 4b — Arabic Companion Safety Notes Placement
Added
- `app/src/main/assets/reference/safety_notes_ar.json`: copied advisor-authored Arabic companion safety notes verbatim (`14` nutrients, `32` ingredients, `sha256: 1591fbb6bd76c489debf4f33a6ad08605ed7c0605a936d6ef25ff8dc7c61e788`), re-saved unchanged through file tools.

Changed
- `app/src/test/java/com/example/safety/SafetyNotesParserAndAssetTest.kt`: updated Arabic repository test to load `safety_notes_ar.json` for `"ar"`, asserting `14` nutrients and `32` ingredients, entry-by-entry parity with English for `ids`, `evidence`, `organs`, `advice` codes, `source` URLs, and `ul.value`, non-blank differing Arabic names (`dhea` retains standard acronym `"DHEA"` with Arabic summary), and zero Arabic-Indic digits (`٠-٩`) across all text fields; retained a dedicated fallback test using missing/invalid paths. No Kotlin production code, string resources, database files, or `safety_notes.json` modified.

## Phase 48A — Hydration (Water Log)
### Part 4 — Arabic Hydration Strings Placement
Added
- `app/src/main/res/values-ar/hydration_strings.xml`: placed advisor-authored Arabic hydration strings verbatim (`31` `hydration_*` keys, `3,065` bytes, `sha256: f8fc029875eb37cb9cf06120ecf5700dd2ca5e93e9b7045cfa0347dc9bed7389`).

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: removed `pendingPhase48AKeys` and its skip rule, added `values-ar/hydration_strings.xml` to XML well-formedness/escaping, key parity (exact count `31`, `hydration_*` prefix, duplicate key check), and placeholder parity (`%1$s`, `%2$s`) checks, and exempted `hydration_entry_time_format` (`%1$s`) from the non-letter skip rule; kept `pendingPhase47BKeys` untouched (`5/5` pass).
- `app/src/test/java/com/example/hydration/HydrationUiAndViewModelsTest.kt`: updated `diaryHydrationCardFitsAt412dpScale1_3Rtl` with `@Config(qualifiers = "ar")` and `2500 ml` logged to render and assert Arabic title (`"الماء"`), progress (`"2500 مل من 2500 مل"`), and goal-reached (`"تم بلوغ هدف الماء اليومي"`) without height/line truncation plus `>= 48dp` quick-add/custom button bounds containment at `412dp`, `fontScale = 1.3`, RTL (`10/10` pass). No Kotlin production code, English strings, database files, or other assets modified.

### Part 3 — Hydration UI & Settings (English Strings Only)
Added
- `app/src/main/java/com/example/hydration/ui/HydrationFormatting.kt`: formats `ML`/`FL_OZ` amounts, presets, editable fields, and error bounds using `PinnedLocaleFormatters`, `HydrationUnits`, `WaterLogValidation`, and `NumberInputNormalizer`; formats entry timestamps with `FormatStyle.SHORT` and `DecimalStyle.STANDARD`.
- `app/src/main/java/com/example/hydration/ui/HydrationDiaryComponents.kt`: `HydrationDiaryCard` (progress bar, logged vs target, remaining or goal reached, `FlowRow` quick-add buttons, custom amount trigger, click-to-open detail sheet), `AddWaterAmountDialog` (validating `1..10_000` ml or converted `fl oz`), and `HydrationDetailSheet` (`ModalBottomSheet` listing entries with 48dp delete buttons and `"How the target is set"` breakdown for `AUTO`/`CUSTOM`).
- `app/src/main/java/com/example/hydration/ui/HydrationSettingsCard.kt`: `HydrationSettingsCard` with enable switch, `AUTO`/`CUSTOM` `FilterChip`s, custom target field (rejecting `< 500` or `> 10_000` ml with inline error), training-day extra field (clamped `0..3_000` ml), `ml`/`fl oz` `FilterChip`s, and source/non-medical-advice note.
- `app/src/test/java/com/example/hydration/HydrationUiAndViewModelsTest.kt`: 10 Robolectric `@Config(sdk = [33])` Compose & ViewModel tests covering disabled/enabled Diary gating, quick-add Snackbar + Undo, out-of-range custom dialog rejection + past-day logging, detail sheet breakdown notes + entry deletion, Day Report empty & food day visibility, reactive `ml <-> fl oz` unit switching preserving stored ml, Settings validation/clamping, and `412.dp` / `fontScale = 1.3` / RTL layout checks.

Changed
- `app/src/main/res/values/strings.xml` & `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: added 31 `hydration_*` English strings (lines 2130–2162) registered in `pendingPhase48AKeys` (`values-ar/` untouched).
- `app/src/main/java/com/example/diary/ui/DiaryViewModel.kt` & `DiaryScreen.kt`: wired `waterLogRepository` and `hydrationUseCase` (`hydrationState`, `hydrationEntries`, `logWater`, `undoAddWater`, `deleteWaterEntry`, `ShowWaterAdded` Snackbar + Undo) and rendered `HydrationDiaryCard` directly below `diary_summary_card`.
- `app/src/main/java/com/example/diary/ui/DayReportViewModel.kt` & `DayReportScreen.kt`: added `hydrationState` to `DayReportUiState` and rendered `DayReportHydrationLine` (`"Water: %1$s of %2$s"`) on both empty and food days when enabled (PDF export untouched).
- `app/src/main/java/com/example/settings/ui/SettingsViewModel.kt`, `SettingsScreen.kt`, & `app/src/main/java/com/example/di/AppViewModelProvider.kt`: exposed hydration settings flows/setters, rendered `HydrationSettingsCard`, and injected `waterLogRepository`/`hydrationUseCase`. No DB, schema, migration, permission, or hydration domain logic changes.

### Part 2 — Domain Target Calculator, Units & Use Case
Added
- `app/src/main/java/com/example/hydration/domain/HydrationTargetCalculator.kt`: pure `AUTO` and `CUSTOM` hydration target calculator reusing `TargetEngine.kt`'s `calculateNutrientDefault("water_g", ...)` lookup from `reference_values.json` (`1 g = 1 ml`), subtracting diary food `water_g`, enforcing the 50% floor (`"app design choice, not an official value"`), adding `hydration_training_extra_ml` on training days, rounding to the nearest 50 ml, and returning a neutral `2500 ml` (`isEstimate = true`) when sex or age is unset.
- `app/src/main/java/com/example/hydration/domain/HydrationUnits.kt` & `HydrationProgress.kt`: pure `mlToFlOz`, `flOzToMl`, and `flOzToRoundedMl` conversions (`1 US fl oz = 29.5735 ml`), preset lists by `HydrationVolumeUnit` (`ML` `[250, 500, 750]`; `FL_OZ` `[8, 16, 24]` stored as `[237, 473, 710]` ml), and `HydrationProgress` (`targetMl`, `loggedMl`, `remainingMl`, `percent` clamped `0..100`, `exceeded`).
- `app/src/main/java/com/example/hydration/domain/HydrationUseCase.kt`: reactive `observeHydration(epochDay)` gated by `hydration_enabled` (returning `HydrationState.Disabled` without reading diary, workout log, water log, or Health Connect when `false`), scaling `water_g` from diary entries via `foodsRepository.getNutrientsForFoodIdsByKeys(..., setOf("water_g"))` + `ServingCalculator.nutrientAmount`, and detecting training days via logged workout sets (`reps > 0` or `durationSeconds > 0`) or Health Connect `ExerciseSessionRecord` (`ActivityExtrasRepository.activityForDay`, never active calories).
- `app/src/test/java/com/example/hydration/`: pure-JVM `HydrationUnitsTest` (5 tests) and `HydrationTargetCalculatorTest` (7 tests), plus Robolectric `HydrationUseCaseTest` (6 tests).

Changed
- `app/src/main/java/com/example/di/AppContainer.kt`: added `hydrationUseCase` to `AppContainer` (with default getter) and lazy instantiation in `DefaultAppContainer`. No database, schema, DAO, UI, Health Connect, permission, or string changes.

### Part 1 — Data Layer, Migration v6 -> v7, Backup & Settings
Added
- `app/src/main/java/com/example/hydration/data/WaterLogEntity.kt`, `WaterLogDao.kt`, `WaterLogRepository.kt`: added Room entity `water_log` (`id`, `date` epochDay, `amount_ml`, `logged_at` ms, optional `label`) with index `index_water_log_date_logged_at` on `(date, logged_at)`, DAO queries (`observeByDate`, `observeTotalMlByDate`, `getTotalMlByDateSync`, `observeLatestByDate`, `getLatestByDateSync`, `getByIdSync`, `getByDateSync`, `getInRangeSync`, `insert`, `update`, `deleteById`, `countAllSync`), and `WaterLogRepository` (`DefaultWaterLogRepository` + `NoOpWaterLogRepository`) validating `amount_ml` in `1..10_000` and sanitizing `label` (trim, cap 60 chars, empty -> `null`) on both insert and update.
- `app/schemas/com.example.diary.data.UserDatabase/7.json`: exported Room schema v7 (`identityHash = 61ca1236925257a9653c1008d0669c62`), verified by `diff -u` and test against `6.json` that all 10 pre-existing tables are byte-identical and only `water_log` was added.
- `app/src/test/java/com/example/hydration/`: pure-JVM tests (`HydrationSchemaAndBackupTest` 3 tests, `WaterLogRepositoryValidationTest` 5 tests) and Robolectric tests (`HydrationBackupAndMigrationTest` 3 tests covering `6 -> 7` migration preserving `diary_entries`/`weight_entries`/`body_measurements`, `v6` `.fitbak` restore into `v7`, and DAO queries).

Changed
- `app/src/main/java/com/example/diary/data/UserDatabase.kt` & `app/src/main/java/com/example/di/AppContainer.kt`: bumped `UserDatabase` `6 -> 7` via `AutoMigration(from = 6, to = 7)` adding `water_log` without touching existing tables, and wired `waterLogRepository` (`NoOpWaterLogRepository` default; `DefaultWaterLogRepository` in `DefaultAppContainer`).
- `app/src/main/java/com/example/backup/data/BackupRestoreEngine.kt` & `app/src/main/java/com/example/backup/domain/BackupModels.kt`: added `7 to "61ca1236925257a9653c1008d0669c62"` to `KNOWN_USER_DB_SCHEMA_HASHES` (leaving `BackupSummary` untouched without `waterLogsCount`) and registered all 5 hydration keys as `Included` in `BackupPreferenceRegistry`.
- `app/src/main/java/com/example/settings/data/AppSettings.kt`: added `HydrationTargetMode { AUTO, CUSTOM }`, `HydrationVolumeUnit { ML, FL_OZ }`, and 5 `AppSettings` keys with default interface implementations (`hydration_enabled` false, `hydration_target_mode` `AUTO`, `hydration_custom_target_ml` 2500 clamped `500..10_000`, `hydration_training_extra_ml` 500 clamped `0..3000`, `hydration_volume_unit` `ML`); added `@Config(manifest = Config.NONE, sdk = [33])` + hydration persistence/clamping tests in `AppSettingsPersistenceTest` (4 tests) and round-trip coverage in `BackupRoundTripTest` (`water_log and hydration settings round trip`, 19 tests total). No UI, target logic, strings, background work, or permissions added.

## Phase 47A — Body Measurements in CSV Export
Added
- `app/src/main/java/com/example/export/domain/BodyMeasurementsCsvExporter.kt`: exports non-dismissed (`ADOPTED` and `PENDING`) rows from `body_measurements` within the selected date range as `body_measurements_<date>.csv` / `body_measurements_<start>_<end>.csv` (UTF-8 BOM, CRLF, RFC 4180 escaping, Locale-independent ASCII formatting), with columns `date,time,metric,value,unit,source,status,is_unusual`. Converts mass/circumference/height values to the user's configured display units (`kg`/`lb`, `cm`/`in`, `%`, `kcal/day`, `level`), omits derived waist-to-hip ratio and `weight_entries`, and writes header-only on empty ranges matching existing CSV exports.
- `app/src/test/java/com/example/export/domain/BodyMeasurementsCsvExportTest.kt`: 6 pure-JVM tests verifying column order/header and UTF-8 BOM, `ADOPTED`+`PENDING` inclusion with `DISMISSED`/`weight_entries`/WHR exclusion, date-range and `ALL_TIME` bounds, unit conversions under `ar-EG` locale, RFC 4180 comma/quote escaping in `source`, and empty-range header-only output.

Changed
- `app/src/main/java/com/example/export/domain/ExportModels.kt`, `ExportDataGatherer.kt`, `AppContainer.kt`: added `ExportDatasetType.BODY_MEASUREMENTS`, `ExportAvailability` body-measurement count/date bounds, `BODY_MEASUREMENTS_HEADER`, wired `bodyMeasurementRepository`, and checked that no separate weight CSV exists (`weight_entries` is not exported as CSV).
- `app/src/main/java/com/example/export/ui/ExportViewModel.kt` & `ExportScreen.kt`: enabled `BODY_MEASUREMENTS` in `canExport`/`ALL_TIME`/`hasAnyData` and added the Body measurements CSV export card reusing the existing SAF `CreateDocument` flow and date presets.
- `app/src/main/res/values/strings.xml` & `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: added 5 English-only `export_csv_body_*` strings registered in `pendingPhase47AKeys` (`values-ar/` untouched); `UserDatabase`, `.fitbak` backup format, and permissions untouched.

## Phase 26 — Write Food Diary Nutrition to Health Connect
### Part 1 — Domain Mapping, Content Hashing, Sync Database & Reconciler
Added
- `app/src/main/java/com/example/healthconnect/nutrition/domain/NutritionNutrientCatalogMapping.kt`: complete 98-nutrient catalog partition mapping 38 catalog keys to Health Connect `NutritionRecord` fields (`mappedFieldByCatalogKey`) and listing all 60 unmapped catalog keys (`unmappedCatalogKeys`), leaving derived (`energyFromFat`, `unsaturatedFat`) and uncatalogued (`chloride`, `folicAcid`) fields unpopulated, with inline comments on `folate_ug` (µg DFE vs plain `Mass`), `vitamin_a_ug` (µg RAE), and `vitamin_e_mg` (mg alpha-tocopherol).
- `app/src/main/java/com/example/healthconnect/nutrition/domain/NutritionRecordMapper.kt`: `NutritionRecordMapper` mapping `DiaryEntryEntity` + scaled `FoodNutrientWithMeta` rows into `MappedNutritionRecord` (`clientRecordId = "fit_diary_<entry id>"`, no zeros for missing nutrients, deterministic SHA-256 `contentHash`, `loggedAt` timestamp when on `entry.date` or local synthetic meal times `08:00`/`12:30`/`15:30`/`19:00` + `endTime = startTime + 1s` with zone offsets).
- `app/src/main/java/com/example/healthconnect/nutrition/domain/NutritionRecordHealthConnectAdapter.kt`: thin adapter converting `MappedNutritionRecord` to `androidx.health.connect.client.records.NutritionRecord` with `Metadata.manualEntry(clientRecordId, clientRecordVersionMs)` (epoch millis).
- `app/src/main/java/com/example/healthconnect/nutrition/domain/NutritionSyncReconciler.kt`: pure reconciler comparing in-scope diary entries (`date >= today - 30 days`) against sync state (`toUpsert`, `toDelete`, `unchanged`), monotonic `nextVersionMs`, and retry `pending` transition helpers without a tombstone table.
- `app/src/main/java/com/example/healthconnect/nutrition/data/`: dedicated device-local `HealthConnectSyncDatabase` (`health_connect_sync.db`, schema `app/schemas/com.example.healthconnect.nutrition.data.HealthConnectSyncDatabase/1.json`, `identityHash = 69cc84ce15a56366640442cfe3aee826`), `NutritionSyncEntity` (`hc_nutrition_sync_state`), `NutritionSyncDao`, and `NutritionSyncRepository` (`DefaultNutritionSyncRepository` / `NoOpNutritionSyncRepository`).
- `app/src/test/java/com/example/healthconnect/nutrition/`: pure-JVM tests (`NutritionNutrientCatalogMappingTest`, `NutritionRecordMapperTest`, `NutritionSyncReconcilerTest`) and Robolectric DAO & `.fitbak` archive-exclusion test (`HealthConnectSyncDatabaseAndBackupExclusionTest`).

Changed
- `app/src/main/java/com/example/di/AppContainer.kt`: added `nutritionSyncRepository` (`NoOpNutritionSyncRepository` default) and lazy `healthConnectSyncDatabase` + `DefaultNutritionSyncRepository` (`health_connect_sync.db`); `UserDatabase.kt` (`v6`), `diary_entries`, `weight_entries`, `.fitbak` backup/restore, `AndroidManifest.xml`, and `values/strings.xml` left untouched.

### Part 4 — Arabic Strings Placement & Fix R
Added
- `app/src/main/res/values-ar/hc_nutrition_strings.xml`: placed all 26 `hc_nutrition_*` Arabic strings byte-for-byte from the approved source (`SHA-256: 282b758154262c8bd1303a8fcfc23584fd8cd327f59ce59682c27150be9011a2`, 29 lines).

Changed
- `app/src/main/java/com/example/settings/ui/SettingsViewModel.kt` (`onRemoveExportedNutritionClick`, lines 609–612): when `hc_nutrition_write_enabled` is `true`, sets it to `false` before calling `nutritionSyncCoordinator.removeAllExportedRecords()`, keeping the `SYNCING`/`_isRemovingExportedNutrition` guard and coordinator `Mutex` serialization intact so subsequent triggers do not re-export records.
- `app/src/main/java/com/example/settings/ui/NutritionHealthConnectSection.kt` & `app/src/main/res/values/strings.xml`: added `hc_nutrition_remove_also_off_note` and displayed it as a second paragraph in the remove confirmation dialog only when the write switch is ON.
- `app/src/test/java/com/example/settings/ui/SettingsNutritionSyncVmTest.kt`: added event-order and zero-sync assertions for Fix R (`removeAll` while ON sets `hc_nutrition_write_enabled` to `false` before `removeAllExportedRecords()` and triggers no sync; `removeAll` while OFF leaves setting untouched and triggers no sync).
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: removed `pendingPhase26Keys` completely and added `values-ar/hc_nutrition_strings.xml` to XML well-formedness, key parity (asserting 26 entries), and placeholder/formatting checks.

### Part 3 — Settings Health Connect UI, Permission Flow & Remove Exported Action
Added
- `app/src/main/java/com/example/settings/ui/NutritionHealthConnectSection.kt`: modular Compose section placed inside the existing Settings Data / Health Connect card (`settings_data_card`), featuring the `"Write nutrition to Health Connect"` switch (default OFF), 30-day/other-app/OFF-behavior help line, neutral `"Permission removed in Health Connect. Nothing is being written."` banner with re-request button when ON + `NO_PERMISSION`, status row (all 6 states, formatted `hc_nutrition_last_write_ms` / `"Not synced yet"`, `PinnedLocaleFormatters`-pinned `exported`/`pending` counts, `"Sync now"` disabled when OFF or `SYNCING`), and `"Remove exported records"` (available even when OFF) with 3-point confirmation dialog.
- `app/src/test/java/com/example/settings/ui/SettingsNutritionSyncVmTest.kt`: pure-JVM ViewModel tests verifying `WRITE_NUTRITION` permission grant/deny flows, already-granted fast path, unavailable handling, OFF preservation, `"Sync now"` disabled gating while OFF/`SYNCING`, `"Remove exported records"` when OFF/ON + all 4 snackbar outcomes, and `NO_PERMISSION` banner gating strictly to ON + `NO_PERMISSION`.
- `app/src/test/java/com/example/healthconnect/nutrition/NutritionSyncCoordinatorTest.kt`: added 14th pure-JVM test verifying debounced sync fires on updates (higher version) and deletes of non-newest `diary_entries` rows (older `date`, `id`, and `loggedAt`).

Changed
- `app/src/main/java/com/example/settings/ui/SettingsViewModel.kt` & `AppViewModelProvider.kt`: added `NutritionExportUiState`, `NutritionExportSnackbarResult`, `PendingHcRequest.NUTRITION` (reusing the single `SettingsScreen` HC permission contract), toggle/re-request/`Sync now`/`Remove exported records` handlers, and wired `nutritionSyncCoordinator` + `nutritionSyncRepository`.
- `app/src/main/java/com/example/settings/ui/SettingsScreen.kt` & `MainScreen.kt`: embedded `NutritionHealthConnectSection` inside `settings_data_card` below `settings_row_health_connect` and connected result snackbars to `MainShell`'s `SnackbarHostState` via `onShowMessage`.
- `app/src/main/res/values/strings.xml` & `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: added 25 English `hc_nutrition_*` string keys (plus `hc_nutrition_remove_also_off_note` in Part 4 / Fix R).

### Part 2 — Health Connect Write Gateway, Sync Coordinator, Manifest & Settings
Added
- `app/src/main/java/com/example/healthconnect/nutrition/domain/NutritionSyncModels.kt`: batch write/delete result models (`NutritionBatchOutcome`, `NutritionWriteResult`, `NutritionDeleteResult`), `NUTRITION_WRITE_BATCH_SIZE = 100`, and coordinator status models (`NutritionSyncStateStatus` `DISABLED`/`NO_PERMISSION`/`UNAVAILABLE`/`IDLE`/`SYNCING`/`ERROR`, `NutritionSyncTrigger`, `NutritionSyncStatus`).
- `app/src/main/java/com/example/healthconnect/nutrition/domain/NutritionSyncCoordinator.kt`: `DefaultNutritionSyncCoordinator` (plus `NoOpNutritionSyncCoordinator`) reconciling 30-day diary entries against `health_connect_sync.db` with `Mutex` serialization and trigger coalescing, batch nutrient loading, skipping empty-nutrient entries so stale records delete, per-batch pending/success transitions, no-loop `NO_PERMISSION`/`UNAVAILABLE` reporting, `removeAllExportedRecords()` (works even on an empty sync table), `syncNow()`, ON/OFF toggle observer (OFF stops without deleting; ON triggers reconcile), and debounced diary Flow observation (`observeRecentEntries`).
- `app/src/test/java/com/example/healthconnect/nutrition/NutritionSyncCoordinatorTest.kt`: 13 pure-JVM tests with fake gateway/repositories verifying initial 30-day sync, higher-version edits, deletes, unchanged no-op, empty-nutrient skip + delete, 250-record batching (100/100/50) for writes/deletes, partial batch pending + retry, permission revoked no-loop, disabled behavior, `Mutex` serialization/coalescing, ON-after-OFF reconciliation, empty/populated `removeAll`, debounced diary observation, and `BackupPreferenceRegistry` classification.

Changed
- `app/src/main/AndroidManifest.xml` & `app/src/test/java/com/example/scanner/MergedManifestPermissionTest.kt`: declared `android.permission.health.WRITE_NUTRITION` (no read/background permissions) and updated `allowedPermissions` in `MergedManifestPermissionTest` (including the 7 pre-existing Phase 25 `READ_*` body measurement permissions plus `WRITE_NUTRITION`).
- `app/src/main/java/com/example/settings/data/AppSettings.kt` & `app/src/main/java/com/example/backup/domain/BackupModels.kt`: added `hc_nutrition_write_enabled` (`Boolean`, default `false`, `Included` in `BackupPreferenceRegistry`) and `hc_nutrition_last_write_ms` (`Long?`, `Excluded` as device-local); no Settings UI yet (Part 3).
- `app/src/main/java/com/example/healthconnect/domain/HealthConnectGateway.kt` & `RealHealthConnectGateway.kt`: added default-implemented nutrition methods (`nutritionWritePermission`, `hasNutritionWritePermission`, `writeNutritionRecords` in batches of 100 using `insertRecords` and `Metadata.manualEntry(clientRecordId, clientRecordVersion)`, `deleteNutritionByClientIds` in batches of 100 using `deleteRecords(NutritionRecord::class, emptyList(), batch)`, `deleteAllOwnNutritionRecords` using `TimeRangeFilter.between(Instant.EPOCH, now + 100y)`), mapping `SecurityException` -> `PermissionRevoked`, SDK unavailability -> `Unavailable`, and rethrowing `CancellationException`.
- `app/src/main/java/com/example/di/AppContainer.kt`, `WorkoutFitnessApplication.kt`, `MainActivity.kt`: wired `nutritionSyncCoordinator` in `AppContainer`, called `start()` on app creation (`WorkoutFitnessApplication.onCreate` line 32 for `APP_START` + diary/setting observers), and requested `APP_RESUME` in `MainActivity.onResume` (line 72) without altering `UserDatabase`, `diary_entries`, diary write paths, or `.fitbak`.

## Phase 46A — Remove Duplicate 3D Session Creation on Tab Entry
Changed
- `FilamentMuscleRenderer.kt`: in `FilamentMuscleViewportFactory.Render`, created `SurfaceView` once via `remember { SurfaceView(context) }` using `LocalContext.current` and passed it directly to `AndroidView(factory = { surfaceView })`, eliminating the nullable `MutableState<SurfaceView?>` key transition (`null -> view`) and dead null checks that previously triggered a duplicate `HIT` and premature `session_init` / `destroy_rest` cycle on warm tab entries; preserved all touch gesture, surface callback, session coordinator, and memory trim behaviors untouched.

## Phase 25 — Body Measurements (Any Source)
### Part 1 — Data Layer, Status Model, Validation, Migration & Backup
Added
- `app/src/main/java/com/example/bodymeasurements/domain/BodyMeasurementModels.kt`: domain models (`BodyMeasurementRecord`, 15 `BodyMeasurementMetricType` entries covering 7 Health Connect and 8 manual-only metrics, `BodyMeasurementSourceType`, `BodyMeasurementImportStatus` `PENDING`/`ADOPTED`/`DISMISSED`, `PlausibilityTier`) and unit converters including `hcPowerToKcalPerDay`, `powerWattsToKcalPerDay`, `metersToCm`, and `computeWaistToHipRatio`.
- `app/src/main/java/com/example/bodymeasurements/domain/BodyMeasurementValidation.kt`: two-level plausibility table (`IMPOSSIBLE`/`UNUSUAL`/`TYPICAL`) across all 15 metrics (with Visceral Fat Level `0..30` typical and `>30..60` unusual), Arabic-Indic numeral normalization, 2-decimal enforcement, unit mix-up hints, ft/in height validation, and future-date checks.
- `app/src/main/java/com/example/bodymeasurements/data/`: `BodyMeasurementEntity` (`body_measurements` table with `(metric_type, epoch_day)`, `(import_status, measured_at_ms)`, and unique `(metric_type, hc_record_id)` indices), `BodyMeasurementDao`, and `BodyMeasurementRepository` (`DefaultBodyMeasurementRepository` + `NoOpBodyMeasurementRepository`).
- `app/schemas/com.example.diary.data.UserDatabase/6.json`: exported Room schema v6 (`identityHash = a39d77b0c35f95bcc028ecbe4d286a5b`) with `weight_entries` untouched.
- `app/src/test/java/com/example/bodymeasurements/`: pure-JVM tests (`BodyMeasurementValidationTest`, `BodyMeasurementSchemaAndBackupTest`) and compile-only Robolectric migration/restore test (`BodyMeasurementBackupAndMigrationTest`).

Changed
- `UserDatabase.kt` & `AppContainer.kt`: bumped `UserDatabase` `5 -> 6` via `AutoMigration(from = 5, to = 6)` adding `BodyMeasurementEntity` without modifying `weight_entries`, and wired `bodyMeasurementRepository`.
- `AppSettings.kt` & `BackupModels.kt`: added `CircumferenceUnit { CM, IN }`, `body_measurements_hc_enabled` (Included, `BOOLEAN`), `circumference_unit` (Included, `STRING`), and `body_measurements_last_sync_ms` (Excluded, device-local Health Connect sync watermark).
- `BackupRestoreEngine.kt`: registered `6 to "a39d77b0c35f95bcc028ecbe4d286a5b"` in `KNOWN_USER_DB_SCHEMA_HASHES`.
- `values/strings.xml` & `ArabicStringsParityTest.kt`: added all Phase 25 English strings and `body_meas_imported_skipped_count` `<plurals>` and registered them in `pendingPhase25Keys`/`pendingPhase25Plurals` (zero Arabic translation added).

### Part 2 — Health Connect Import, De-Duplication, Adopt/Dismiss & Exclusion Proofs
Added
- `app/src/main/java/com/example/bodymeasurements/domain/BodyMeasurementSyncModels.kt`: neutral domain models (`RawBodyMeasurementRecord`, `RawBodyMeasurementSnapshot`, `BodyMeasurementSyncResult`, `BodyMeasurementSyncError`, `BodyMeasurementMetricPermissionState`), `BodyMeasurementHealthConnectConversions` (meters→cm, Mass→kg, Percentage, Power→kcal/day), and `BodyMeasurementDuplicateMatcher` (+/-60s tolerance & 1-decimal weight match).
- `app/src/main/java/com/example/healthconnect/domain/RealHealthConnectBodyMeasurementsReader.kt`: paginated (30-day window, max 200/type), per-type fail-soft reader across all 7 Health Connect records (`Weight`, `Height`, `BodyFat`, `LeanBodyMass`, `BoneMass`, `BodyWaterMass`, `BasalMetabolicRate`).
- `app/src/main/java/com/example/bodymeasurements/domain/BodyMeasurementSyncUseCase.kt`: pure-Kotlin all-origin importer resolving `source_label` via `appLabelLookup` (package-name fallback), dropping `IMPOSSIBLE` reads without storing, flagging `UNUSUAL`, preserving idempotency across `PENDING`/`ADOPTED`/`DISMISSED`, suppressing duplicates into `DISMISSED` (including same-date 1-decimal `weight_entries` matches), gating on `body_measurements_hc_enabled`, and updating `body_measurements_last_sync_ms`.
- `app/src/main/java/com/example/bodymeasurements/domain/BodyMeasurementAdoptionManager.kt`: UI-agnostic `adoptSingle`, `resolveWeightConflict`, `adoptAllTypical`, `dismissPending`, and `deleteRecord` mirroring `WeightLogViewModel` (`WeightLogViewModel.kt:233-251`) and `WeightProfileLinkHelper`.
- `app/src/test/java/com/example/bodymeasurements/`: pure-JVM `BodyMeasurementSyncAndConversionsTest` and `BodyMeasurementAdoptAndExclusionTest` proving sync rules, partial grants, weight conflict/calorie-link parity, and exclusion of `PENDING`/`DISMISSED` rows from Weight Log, Trend, PDF observations, Diary, and Targets.

Changed
- `AndroidManifest.xml`, `values/strings.xml`, `ArabicStringsParityTest.kt`, & `PermissionsRationaleActivity.kt`: declared the 7 read-only `android.permission.health.READ_*` body measurement permissions (no writes) and displayed `health_connect_rationale_body_measurements_note` (pending Arabic translation).
- `HealthConnectGateway.kt`, `RealHealthConnectGateway.kt`, & `AppContainer.kt`: added default-implemented body measurement permission & read methods and wired `bodyMeasurementSyncUseCase` / `bodyMeasurementAdoptionManager`.

### Part 3 — Body Measurements UI (Health Connect Types, Progress Card & Navigation)
Added
- `app/src/main/java/com/example/bodymeasurements/domain/BodyMeasurementFormatting.kt`: display conversion & formatting helpers (kg/lb, cm/in, ft/in, %, kcal/day), metric name/unit/mixup hint resource mappings, and plausibility bounds range formatter using `PinnedLocaleFormatters`.
- `app/src/main/java/com/example/bodymeasurements/ui/ProgressBodyMeasurementsCard.kt`: `ProgressBodyMeasurementsCardViewModel` and `ProgressBodyMeasurementsCard` displaying up to 3 latest `ADOPTED` non-weight measurements with dates (or neutral `body_meas_nav_subtitle` empty state) without ever launching a Health Connect permission dialog.
- `app/src/main/java/com/example/bodymeasurements/ui/BodyMeasurementsViewModel.kt` & modular UI files (`BodyMeasurementsScreen.kt`, `BodyMeasurementsSyncCard.kt`, `BodyMeasurementsImportedCard.kt`, `BodyMeasurementsMetricCards.kt`, `BodyMeasurementsCircumferenceCard.kt`, `BodyMeasurementsManualDialog.kt`, `BodyMeasurementDatePickerDialog.kt`, `BodyMeasurementsReviewDialogs.kt`, `BodyMeasurementsUiModels.kt`, `BodyMeasurementsPermissionHelper.kt`):
  - Full `BodyMeasurementsScreen` supporting `body_measurements_hc_enabled` toggle, 7-state Health Connect permission banner (including `PartialGrant` listing missing metrics & `DeniedOpenSettings`), Health Connect sync + last-synced timestamp + 30-day window note.
  - Imported pending section (hidden when empty & no skipped records) with last-sync-only impossible skipped count, `"Adopt all"`, single `Adopt`/`Dismiss`, `"Unusual"` badge & confirmation, Weight same-day conflict (`Replace`/`Keep existing`), and `BodyMeasurementProfileWeightLinkDialog` mirroring `WeightLogScreen.kt:658-752`.
  - Weight Log link card (opens `Screen.WeightLog`), expandable history cards (latest 5 entries, source labels, notes, delete confirmation) for the 6 non-weight HC metrics (`Height`, `Body fat`, `Lean body mass`, `Bone mass`, `Body water mass`, `BMR`) with recorded-measurement-only disclaimers, circumference unit toggle (`cm`/`in`), and manual entry dialog (using `availableManualMetrics` excluding `Weight` with redirect link, `FT_IN` feet/inches fields, date picker forbidding future dates, `UnitMixupHint`, and unusual confirmation).
- `app/src/test/java/com/example/bodymeasurements/BodyMeasurementsViewModelTest.kt` & `BodyMeasurementsLayoutTest.kt`: pure-JVM ViewModel/card-VM tests and Robolectric Compose layout tests (320dp, `2.0x` font scale, RTL, Classic Light/Dark & Editorial).

Changed
- `Screen.kt`, `ProgressScreen.kt`, `MainScreen.kt`, `AppViewModelProvider.kt`: added `Screen.BodyMeasurements` (`"body_measurements"`, hiding bottom bar & navigation rail), placed `ProgressBodyMeasurementsCard` below `ProgressBodyWeightCard` on `ProgressScreen`, and registered `ProgressBodyMeasurementsCardViewModel` & `BodyMeasurementsViewModel`.
- `values/strings.xml` & `ArabicStringsParityTest.kt`: added 27 new English UI strings and registered them in `pendingPhase25Keys` (zero Arabic translation added).

### Part 4 — Manual-Only Metrics, Waist-to-Hip Ratio & Accessibility Polish
Added
- `app/src/main/java/com/example/bodymeasurements/ui/BodyMeasurementsCircumferenceCard.kt`: added neutral `BodyMeasurementsWaistToHipRatioCard` (plain 2-decimal ratio via `formatWaistToHipRatio` with `body_meas_whr_helper`, shown only when both latest Waist and Hip entries exist, no thresholds or status colors) and `BodyMeasurementsSectionEmptyNote`.
- `app/src/test/java/com/example/bodymeasurements/BodyMeasurementsViewModelTest.kt` & `BodyMeasurementsLayoutTest.kt`: added pure-JVM tests for Skeletal Muscle Mass, Visceral Fat Level + optional `sourceLabel`, cm/in circumference conversion & mix-up hints, WHR computation/deletion, and Progress card manual-only inclusion, plus Robolectric layout coverage for empty states, WHR card, `CircumferenceUnit.IN`, `VISCERAL_FAT_LEVEL`, and the `Source / device (optional)` field at `320.dp`, `2.0x` font scale, and RTL.

Changed
- `BodyMeasurementRepository.kt` & `BodyMeasurementFakeRepos.kt`: added optional `sourceLabel: String? = null` (trimmed/capped to 60 chars) to `insertManual`.
- `BodyMeasurementFormatting.kt`: formatted `VISCERAL_FAT_LEVEL` as a plain number (`level, not area` helper shown separately) and added `formatWaistToHipRatio`.
- `BodyMeasurementsUiModels.kt` & `BodyMeasurementsViewModel.kt`: enabled `ALL_LOGGABLE_METRICS` (14 non-weight metrics), added `sourceLabelInput` to `ManualEntryDialogState`, computed `waistToHipRatio` in `uiState`, and cleared `sourceLabelInput` when switching metrics.
- `BodyMeasurementsScreen.kt`, `BodyMeasurementsManualDialog.kt`, `BodyMeasurementsMetricCards.kt`, `BodyMeasurementsImportedCard.kt`: added **Additional Composition** (`SKELETAL_MUSCLE_MASS`, `VISCERAL_FAT_LEVEL`) and **Circumferences** (`WAIST`, `HIP`, `NECK`, `CHEST`, `UPPER_ARM`, `THIGH`) sections with section empty notes, optional `Source / device (optional)` input rendered as `Manual (<label>)` on cards and history rows, `level, not area` helper on Visceral Fat Level, `softWrap = true` metric chips, and metric-specific `contentDescription` semantics on `Adopt`, `Dismiss`, `Add`, and `Delete` controls.
- `values/strings.xml` & `ArabicStringsParityTest.kt`: added 9 Part 4 English strings and registered them in `pendingPhase25Keys` (zero Arabic translation added).

### Part 5 — Arabic Strings Placement & Cleanup
- Placed `app/src/main/res/values-ar/body_measurements_strings.xml` byte-for-byte (`122` strings + `1` plural), deleted the `6` unused `body_meas_*` keys from `values/strings.xml`, and removed Phase 25 pending lists from `ArabicStringsParityTest` with full parity checks.

## Phase 45A — Release Hygiene Audit (Read-Only)
Completed a read-only release hygiene audit of the merged release manifest (`processReleaseMainManifest`, 9 app components and 11 library-merged components with zero unexported violations), all 21 merged permissions (19 app-declared and 2 library-merged, all verified against production callers), ML Kit barcode bundling (`com.google.mlkit:barcode-scanning:17.3.0` bundled model plus transitive `datatransport` telemetry/network components), single-host Open Food Facts networking gated by `onlineBarcodeLookupEnabled`, `Log.d`/`Log.v`/`println`/`printStackTrace` output (2 benign `Log.d` calls logging no user PII), and the compile-only Phase 44A Robolectric/Compose UI test inventory; no manifest, permission, logging, or behavioral changes were made.

## Phase 44A Part 7B — Arabic + RTL PDF Rendering Behind Switch
Added
- `app/src/main/res/values-ar/pdf_report_strings.xml`: copied byte-for-byte from user-provided Arabic PDF report translations (49 `export_pdf_*` strings; non-letter `%` and `#` headers omitted per skip list).
- `app/src/main/java/com/example/export/domain/PdfArabicFonts.kt`: `PdfTypefaceSet` selecting Noto Sans Arabic weights by role (400 regular body/cells, 600 semibold subheaders/table headers/labels, 700 bold report/section titles >= 12pt), fail-soft loader `PdfArabicFonts.loadOrNull(context)` logging warning tag `PdfArabicFonts` on failure, and `resolveEffectiveLanguage`.
- `app/src/main/java/com/example/export/domain/PdfBidiHelper.kt`: mixed-text BiDi wrapping (`BidiFormatter.getInstance(true)` with pure-JVM fallback), table column & cell mirroring (`mirrorColumns`, `mirrorCells`), and `StaticLayout` physical alignment resolver (`resolveAlignment`).
- `app/src/test/java/com/example/export/domain/PdfBidiAndMirroringTest.kt` & `ArabicPdfRenderingFallbackTest.kt`: pure-JVM BiDi/mirroring/writer-layout tests plus Robolectric font-role and fail-soft fallback tests.

Changed
- `PdfStringProvider.kt`, `PdfObservationModels.kt`, `PdfObservationsEngine.kt`, `AndroidPdfObservationTextResolver.kt`, `PdfReportBuilder.kt`: localized nutrient names & category headers via `NutrientDisplayNames` in `PdfLanguage.AR` (keeping food, exercise, and muscle names English and category sort order canonical) and wrapped mixed Arabic + English/number/range/date runs with BiDi markers while preserving Latin digits (`0-9`) and `.` decimals.
- `PdfReportPaginator.kt` & `PdfReportWriter.kt`: when `strings.isRtl` is true, applied Noto Sans Arabic typefaces, `FIRSTSTRONG_RTL`, right-aligned headings/paragraphs/categories/captions, mirrored table columns/cells (preserving Flag alert tint at index 0), mirrored footer & key-value positions, LTR-pinned body figures & swatch legend (`0.5-3.5`..`16+`), and wider RTL legend bounds while keeping the English PDF path byte-identical.
- `ExportDataGatherer.kt` & `AppContainer.kt`: wired `pdfFontLoader`, `englishPdfStringProvider`, and `englishObservationTextResolver`, falling back cleanly to the full English PDF if Noto Sans Arabic fails to load.
- `ArabicStringsParityTest.kt` & `ArabicPdfLocaleAndStringsTest.kt`: extended parity checks across `values-ar/pdf_report_strings.xml` (`49` keys) and removed the temporary 7A pending-key list.
- `ArabicPdfRenderingFallbackTest.kt`: updated stale `"فيتامين C"` assertions to `"فيتامين ج"` (exact equality) and added `"فيتامين د"` assertion to match `values-ar/nutrient_names.xml`.

## Phase 44A Part 7A — Arabic PDF Switch, Locale Rule & PDF String Migration
Added
- `app/src/main/java/com/example/export/domain/PdfLocaleResolver.kt`: single source of truth (`PdfLanguage { EN, AR }`) resolving `AR` only when resolved app language is `"ar"` AND `arabic_pdf_enabled` is ON, with `createPdfResourceContext` returning `ar-u-nu-latn` + RTL or `Locale.ENGLISH`.
- `app/src/main/java/com/example/export/domain/PdfStringProvider.kt`: `PdfStringProvider` interface, `EnglishPdfStringProvider` default/test implementation preserving exact English literals, and `AndroidPdfStringProvider` backed by `PdfLocaleResolver.createPdfResourceContext`.
- `app/src/main/res/values/strings.xml`: added `developer_setting_arabic_pdf`, `developer_setting_arabic_pdf_desc`, `export_pdf_english_only_note`, and 51 `export_pdf_*` PDF report keys (49 translatable + 2 non-letter headers `export_pdf_header_percent` and `export_pdf_header_number_sign`); Arabic PDF report translations held for Part 7B.
- `app/src/test/java/com/example/export/domain/ArabicPdfLocaleAndStringsTest.kt`: pure-JVM tests for the 2x2 locale switch matrix, Latin numeral pinning, character-for-character English string migration parity, and Part 7A pending `values-ar/` exclusion checks.

Changed
- `AppSettings.kt`, `BackupModels.kt`, `SettingsViewModel.kt`, `SettingsScreen.kt`: added persisted boolean `arabic_pdf_enabled` ("Arabic PDF (experimental)", default `false`, included in `BackupPreferenceRegistry`, gated under `developerOptionsUnlocked`).
- `AndroidPdfObservationTextResolver.kt`, `PdfReportBuilder.kt`, `PdfReportPaginator.kt`, `PdfReportWriter.kt`, `ExportDataGatherer.kt`, `AppContainer.kt`: wired `PdfLocaleResolver` and `PdfStringProvider` across all hardcoded English PDF report strings while pinning `MuscleRegion.titleRes` (`muscle_region_*`) to English and leaving PDF layout/geometry untouched.
- `ExportViewModel.kt` & `ExportScreen.kt`: added `showPdfEnglishOnlyNote` (`export_pdf_english_only_note`) displayed in the PDF export card only when app language is Arabic and `arabic_pdf_enabled` is OFF.
- `values-ar/strings.xml` & `ArabicStringsParityTest.kt`: added Arabic strings for `developer_setting_arabic_pdf`, `developer_setting_arabic_pdf_desc`, and `export_pdf_english_only_note` (`>= 1363`); tracked the 49 pending PDF keys; stripped `\uXXXX` and backslash escapes in `hasTranslatableLetters`.
- `AppVisualThemeSettingsTest.kt`, `AppVisualThemeBackupTest.kt`, `ExportViewModelTest.kt`: added pure-JVM persistence/backup tests and Robolectric `showPdfEnglishOnlyNote` state tests for `arabicPdfEnabled`.

## Phase 44A Part 7 Addition — Arabic Nutrient & PDF Observations Resources
Added
- `app/src/main/res/values-ar/nutrient_names.xml` (104 strings: `98 nutrient_name_*` + `6 category_*`) and `app/src/main/res/values-ar/pdf_observations.xml` (24 `export_pdf_obs_*` strings + 4 `export_pdf_obs_*` plurals), copied byte-for-byte with zero edits.
- `app/src/main/res/values-ar/strings.xml`: added `<string name="export_pdf_section_observations">الملاحظات</string>` (resolved via `AndroidPdfObservationTextResolver.sectionTitle()` / `PdfObservationsEngine.build()`).

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: extended all parity checks (XML/escaping, file-placement rules, duplicate-key detection across files, placeholder sets, 5 plural quantities `one/two/few/many/other`, Latin digits only) across `values-ar/strings.xml` (`>= 1360`), `values-ar/nutrient_names.xml` (`98 + 6`), and `values-ar/pdf_observations.xml` (`24 + 4`).
- `app/src/test/java/com/example/util/LocaleWrapRobolectricTest.kt`: replaced stale English fallback `"5 exercises"` assertion with Arabic letter + ASCII digit checks (`no U+0660..U+0669 / U+06F0..U+06F9`) and added Arabic plural assertions for quantities `two` (2) and `few` (3).

## Phase 44A Part 6G — Plurals, Stored-Label Display Mapping & Arrow Strings
Added
- `app/src/main/res/values-ar/strings.xml`: added all 15 non-PDF `<plurals>` blocks with 5 Arabic quantities (`one`, `two`, `few`, `many`, `other`; no `zero`), translated `food_category_custom` / `food_category_supplement` / `food_category_recipe` / `food_portion_one_serving` (`1 حصة`), and added directional `foods_my_foods_arrow` (`←`), bringing total Arabic strings to `1359` + `15` plurals while leaving all 4 `export_pdf_obs_*` plurals and non-directional symbols untouched.
- `app/src/main/java/com/example/util/FoodLabelDisplay.kt` (`com.example.util`): UI-only resolver localizing persisted default category (`Custom`, `Supplement`, `Recipe`) and `"1 serving"` portion constants while passing user-entered/custom labels through unchanged; canonical English persisted values, DB/backup/CSV/PDF/search remain unaltered.
- `app/src/test/java/com/example/util/FoodLabelDisplayTest.kt`: pure-JVM tests verifying English XML byte-identity, Arabic localization of known constants, unchanged passthrough for unknown values in EN/AR, and formatted `"1 × 1 حصة"` recipe breakdown rendering.

Changed
- `app/src/main/res/values/strings.xml` & UI display sites (`FoodsScreen.kt`, `MyFoodsScreen.kt`, `FoodDetailScreen.kt`, `DiaryScreen.kt`, `DayReportScreen.kt`, `EditEntryDialog.kt`, `OnlineFoodPreviewScreen.kt`): wired `FoodLabelDisplay` at display call sites only while keeping Form inputs, ViewModels, `selectedUnit` IDs, prefill args, and `isOneServingLabel` supplement plural checks canonical.
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: enforced all 15 non-`export_pdf_obs_*` Arabic plurals (5 quantities, no `zero`, matching placeholders, Latin digits), forbade `export_pdf_obs_*` plurals in Arabic, bumped minimum string count to `1359`, and exempted/verified directional `foods_my_foods_arrow == "←"`.

## Phase 44A Part 6F — Arabic Strings Batch 6 (Remaining 151 Keys to EOF) & Safety Audit
Added
- `app/src/main/res/values-ar/strings.xml`: translated the remaining 151 translatable `<string>` keys in file order through the end of `values/strings.xml` (`vitals_sleep_stage_light` through `tracker_chip_error`; cumulative `1354`), skipping `vitals_sleep_bed_wake`, `activity_session_row_meta`, `personal_use_contact_info`, `license_*_text`, `export_pdf_obs_*`, `nutrient_name_*`, and holding back `export_pdf_section_observations` (used in PDF via `AndroidPdfObservationTextResolver.kt:16`).

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: updated minimum Arabic string count check to `1354`.

## Phase 44A Part 6E — Arabic Strings Batch 5 (303 Keys) & Safety Audit
Added
- `app/src/main/res/values-ar/strings.xml`: translated the next 303 translatable `<string>` keys in file order (`copy_day_duplicate_warning` through `vitals_metric_blood_glucose`; cumulative `1203`), skipping `<plurals>` (`weight_chart_entries_count`, `weight_chart_days_span`, `saved_meal_item_count`, `exercise_chart_sessions_count`), `translatable="false"` (`placeholder_en_dash`, `placeholder_em_dash`, `diagnostics_*` 7 keys), and 25 no-letter/format-only keys.

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: updated minimum Arabic string count check to `1203`.

## Phase 44A Part 6D — Arabic Strings Batch 4 (300 Keys) & Safety Audit
Added
- `app/src/main/res/values-ar/strings.xml`: translated the next 300 translatable `<string>` keys in file order (`error_salt_label_negative` through `copy_meal_duplicate_warning_single`; cumulative `900`), skipping `license_muscles_3d_text`, `diagnostics_*` (25 keys), and no-letter/format-only keys (13 keys).

Changed
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: updated minimum Arabic string count check to `900`.

## Phase 44A Part 6C — Arabic Strings Batch 3 (250 Keys) & Safety Audit
Added
- `app/src/main/res/values-ar/strings.xml`: translated the next 250 translatable `<string>` keys in file order (`food_detail_source_supplement_format` through `error_salt_label_invalid_number`; cumulative `600`), skipping `<plurals>`, `muscle_region_*`, `license_ofl_1_1`, `license_open_food_facts_text`, and no-letter/format-only strings (`format_serving_multiplier_no_grams`, `format_serving_standard_no_grams`, `label_set_row_number`, `workout_summary_line`, `workout_summary_no_volume`, `workout_last_time_weight_reps`, `format_label_with_unit`, `off_preview_value_missing`).

Changed
- `app/src/main/res/values-ar/strings.xml`: updated `helper_supplement_micronutrients` wording (`«حقائق المكمل الغذائي»`).
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: updated minimum Arabic string count check to `600`.

## Phase 44A Part 6B — Arabic Strings Batch 2 (200 Keys), Rules Doc & Parity Negative Tests
Added
- `docs/ARABIC_TRANSLATION_RULES.md`: saved verbatim Arabic UI translation rules and glossary for batch continuity.
- `app/src/main/res/values-ar/strings.xml`: translated the next 200 translatable `<string>` keys in file order (`goal_maintain` through `badge_supplement`; cumulative `350`), skipping format-only `%1$s: %2$s %3$s` (`format_food_contribution`) and `%1$s (%2$s)` (`source_item_with_count`).
- `negativeFixturesFailValidation` in `ArabicStringsParityTest.kt`: verifies parity validation rejects in-memory XML fixtures with a removed `%1$s`, an added `%d`, mismatched literal `\n` count, and an unescaped apostrophe, and raises minimum string count assertion to 350.

Changed
- `app/src/main/res/values-ar/strings.xml`: updated wording for `activity_very` (`نشاط عالٍ جداً`) and `activity_light_desc` (`تقف على قدميك جزءاً من اليوم...`).

## Phase 44A Part 6A — Arabic Strings Batch 1 (150 Keys) & Parity Test
Added
- `app/src/main/res/values-ar/strings.xml`: translated the first 150 translatable `<string>` keys in file order from `app/src/main/res/values/strings.xml` (`tab_diary` through `label_weight_goal`), skipping `app_name`, `translatable="false"`, `category_*`, and placeholder-only (`%1$s %2$s`, `%1$d`) entries.
- `app/src/test/java/com/example/ui/ArabicStringsParityTest.kt`: pure-JVM parity test verifying XML well-formedness, escaping, skip-list compliance, placeholder multisets/order, `\n` and `<` counts, Latin digits only, leading/trailing whitespace, no duplicate keys, no overlap with `values-ar/nutrient_names.xml` when present, and `<plurals>` parity when present.

## Phase 44A Part 5 — RTL Layout & Arabic Typography Fixes
Added
- `app/src/test/java/com/example/ui/MainNavigationRailEdgeTest.kt`: pure-JVM unit tests for `railEdgeX` computing navigation rail divider and accent bar positions under LTR and RTL.
- `arabicEditorialTypographyRules` test in `ThemeTokensTest.kt`: verifies Arabic Editorial typography specs have `letterSpacing = 0.sp` and `lineHeight >= fontSize * 1.4f` across all 15 roles while English Editorial and Classic tokens remain strictly byte-identical.
- Part 5.1 RTL Compose layout tests (compile-verified Robolectric tests at 320 dp / 2.0x with `LocalLayoutDirection = Rtl`): `LanguageSettingsRtlUiTest.kt` (`app_language_switch` and segmented options) and `MainNavigationRail fits cleanly at 320dp fontScale 2_0 in RTL Editorial theme` in `LandscapeNavigationAndShellTest.kt`.

Changed
- `EditorialTokens.kt`: added `toArabicTextStyle` and `buildArabicTypography` enforcing zero tracking (`letterSpacing = 0.sp`) and relaxed line height (`max(lineHeightSp, sizeSp * 1.4f)`) for Arabic Editorial styles.
- `MainNavigationRail.kt`: extracted pure function `railEdgeX(isRtl, totalWidth, strokeWidth, edge)` and updated divider and active accent bar drawing to mirror correctly under RTL.
- LTR-pinned figures and charts: wrapped plotting and anatomical figure areas in `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr)` (`ExerciseMusclesFigure.kt`, `BodyMapFigure.kt`, `NutritionTrendScreen.kt`, `ExerciseProgressChart.kt`, `WeightTrendChart.kt`, `NutrientRadarChart.kt`, `CalorieRingCanvas.kt`) so charts, body maps, and rings retain LTR geometry while titles, legends, captions, center text, and `ProgressVolumeComponents.kt` swatches/lists mirror normally under RTL; explicit `textMeasurer.measure(..., layoutDirection = ...)` keeps Arabic BiDi labels ordered in `NutrientRadarChart` and `NutritionTrendScreen`.
- Directional icons and drawables audit confirmed all non-AutoMirrored arrow icons use `Icons.AutoMirrored.*`, `res/drawable/` has no directional arrow vectors needing `autoMirrored`, and 3D `FilamentMuscleRenderer.kt` remains untouched.

## Phase 44A Part 4 — Nutrient & Group Display-Name Layer
Added
- `app/src/main/res/values/strings.xml`: generated all 98 translatable `nutrient_name_<key>` strings from `app/src/main/assets/foodsdata/nutrients.json` matching the exact English catalog names.
- `app/src/main/java/com/example/util/NutrientDisplayNames.kt` (`com.example.util`): single UI-layer resolver mapping all 98 nutrient keys (`nutrientStringResByKey`) and the 6 canonical groups (`groupStringResByName` -> existing `category_general`/`vitamins`/`minerals`/`carbohydrates`/`lipids`/`protein`), unknown-key/group fallback, Compose helpers backed by `LocalContext.current.resources`, and bilingual `matchesSearch` matching both English and localized names/groups.
- `app/src/test/java/com/example/util/NutrientDisplayNamesTest.kt`: pure-JVM tests T1–T5 verifying all 98 catalog entries and XML values, map integrity, unknown fallback, bilingual search matching, and English byte-identity across all changed screens.

Changed
- Switched UI nutrient/group display sites to `NutrientDisplayNames`: `DayReportScreen.kt`, `NutrientRadarChart.kt`, `TargetsScreen.kt` (unifying category tab mapping), `HighlightedNutrientsDialog.kt` (bilingual search + localized item/group), `FoodDetailScreen.kt` (replacing private `getCategoryStringRes`), and `CustomFoodScreen.kt` (bilingual micronutrient search + group header + field label); ViewModels, domain aggregators, database, JSON catalogs, CSV export, and all `Pdf*` files remain canonical English.

## Phase 44A Part 2.1 & Part 3 — System Locale List & Noto Sans Arabic
Added
- Bundled static `Noto Sans Arabic` TTFs in `app/src/main/res/font/` (`noto_sans_arabic_regular.ttf` 400, `noto_sans_arabic_semibold.ttf` 600, `noto_sans_arabic_bold.ttf` 700; total 576,944 B / 563.4 KiB; no 500 weight file).
- `app/src/main/assets/licenses/OFL_NotoSansArabic.txt`: official `notofonts/arabic` SIL OFL 1.1 text verbatim, plus `license_font_noto_sans_arabic_name` in `strings.xml`, a 4th `FontLicenseCard` in `LicensesScreen.kt`, and asset check in `LicenseReaderTest.kt`.
- Pure-JVM tests: `selectSystemLocalePicksFirstArOrEn` in `LocaleHelperTest.kt`, and `arabicEditorialFontMatrixAndMono`, `arabicFontFallbackOnLoaderError`, `notoSansArabicMapsMediumToRegular` in `ThemeTokensTest.kt`.

Changed
- `LocaleHelper.kt`: `resolveSystemLocale` now scans the full `configuration.locales` list via `selectPreferredSystemLocale(locales)` and picks the first `"ar"` or `"en"` locale (with `Locale.ENGLISH` fallback and preserved signature/region such as `en-GB`).
- `EditorialTokens.kt` & `Theme.kt`: added `EditorialFontResources.notoSansArabic` (with `FontWeight.Medium` mapped to Regular), `arabicFamilyOrNull`, `selectFontFamily`, and `typographyFor(visualTheme, languageTag)` driven by `LocalConfiguration.current.locales[0]?.language`; Editorial Arabic uses Noto Sans Arabic while keeping `spaceMono` on `monoLg`/`monoMd`/`monoSm`, English Editorial typography byte-identical, and Classic unchanged, falling back to `FontFamily.SansSerif` if font loading throws.

## Phase 44A Part 2 — Step 0 Fixes + Locale Plumbing & Language Setting
Added
- `LocaleHelper.kt` (`com.example.util`): single `createConfigurationContext` mechanism on all API levels resolving `(AppLanguage, systemLocale)` (`ARABIC` / `"ar"` OS always resolves to `ar-u-nu-latn` with RTL layout direction and Latin `0-9` `%d` digits; `ENGLISH` on `"en"` OS leaves context unwrapped; unsupported OS languages fall back to English), plus `Context.findActivity()`.
- `AppLanguage { SYSTEM, ENGLISH, ARABIC }` in `AppSettings` (`"app_language"`, default `SYSTEM`, registered as `Included(PrefStore.APP_SETTINGS, "app_language", PrefValueType.STRING)` in `BackupPreferenceRegistry`), `SettingsViewModel` (`appLanguage`, `setAppLanguage`, channel/widget refresh hook), and Appearance `Language` segmented control (`System default`, `English`, `العربية` marked `translatable="false"`) in `SettingsScreen`. Note: Arabic mode renders English UI strings in RTL layout with Latin digits until `values-ar/strings.xml` is added in Part 6.
- Tests: `LocaleHelperTest` (pure-JVM), 5 `AppLanguage` tests in `AppVisualThemeSettingsTest`, `appLanguageRegisteredInBackup` in `AppVisualThemeBackupTest`, `regexValidationFollowsNormalizer` in `NumeralSafetyTest`, and `LocaleWrapRobolectricTest` (compile-verified).

Changed
- Wrapped base contexts in `WorkoutFitnessApplication`, `MainActivity`, and `PermissionsRationaleActivity`; resolved non-Activity resource contexts via `LocaleHelper.localized` in `TodayWidgetUpdater`, `ReminderNotificationChannels`, `ReminderNotificationPoster`, `AndroidPdfObservationTextResolver`, `CustomFoodFormViewModel`, and `ProfileEnergyScreen`; updated `Theme.kt` and `SettingsScreen.kt` to use `findActivity()`.
- Step 0a (`WorkoutsScreen.kt`): updated `MuscleFilterDropdown` and `EquipmentFilterDropdown` `ArrowDropDown` icon tint to `LocalContentColor.current`, matching `SourceFilterDropdown` contrast across Classic and Editorial Light/Dark themes.

## Phase 44A Part 1 — Arabic + RTL Preparation: Numeral Safety
Added
- `NumberInputNormalizer.kt` & `PinnedLocaleFormatters.kt` (`com.example.util`): pure input normalizer (`Arabic-Indic U+0660..0669`, `Extended Arabic-Indic U+06F0..06F9`, `Fullwidth U+FF10..FF19`, `U+066B '٫'` -> `'.'`, `U+060C '،'` -> `','` always, `U+066C '٬'` stripped always, trimmed spaces; `parseIntOrNull`, `parseLongOrNull`, `parseDoubleOrNull`, `parseFloatOrNull`) and shared Latin-digit output formatters (`Locale.US` / `DecimalStyle.STANDARD` preserving localized month/weekday/AM-PM names).
- `NumeralSafetyTest.kt` & `RecipeEditorViewModelTest.kt`: pure-JVM tests covering normalizer edge cases, comma-accepting vs comma-rejecting decimal sites (`"٧٠،٥"` vs `"70,5"`, `"1,5"`, `"١٬٢٠٠"`), Arabic-digit integer inputs (`age`, `sets`, `reps`, `duration`, `servings`), Latin-digit output pinning under `Locale("ar")` / `Locale("ar", "EG")`, and English byte-identity.

Changed
- Pinned all `Locale.getDefault()` number/date formatters, unpinned `String.format` (`NutrientRadarChart`, `DiagnosticsScreen`, `SavedMealsBottomSheet`, `NutritionTrendScreen`), `NumberFormat`/`DecimalFormat` (`VitalsPresentation`, `ActivityExtrasPresentation`, `HealthConnectModels`, `TodayWidgetDomain`, `WeightFormatter`), and `DateTimeFormatter` call sites to Latin digits (`0-9`) and `.` decimals via `PinnedLocaleFormatters`.
- Routed all 35 decimal `toDoubleOrNull` / `toFloatOrNull` parse sites across 13 files and all 16 user-typed integer `toIntOrNull` parse sites (`RecipeEditorViewModel`, `ProfileEnergyViewModel`, `RoutineEditorScreen`, `RoutineValidation`, `WorkoutValidation`) through `NumberInputNormalizer`; removed dead `preserveCommaAsDecimal` parameter from all callers.

## Phase 42C — Test fix + 4 small UI/data fixes
Fixed
- `SubmuscleSettingsAndUiTest.kt`: added `performScrollTo()` before `assertIsDisplayed()` on `muscle_3d_submuscle_coverage_table` after expanding the coverage card at 320 dp / 2.0x font scale.
- `FoodsScreen.kt` (Part B1): replaced the subtitle + badge `Row` with `FlowRow` (centered item alignment) and added `maxLines = 1, softWrap = false` to `sample_badge_*` and `supplement_badge_*` in both `FoodCardItem` and `RecentFrequentFoodCardItem`.
- `DayNutrientAggregator.kt`, `FoodsScreen.kt`, `strings.xml`, `LastServingFormatTest.kt` (Part B2): added `formatLastServing` reusing `formatBreakdownPortion` (`formatServingQuantity`, `isOneServingLabel`, `pluralQuantityForServing`, `R.plurals.format_serving_count`, `format_serving_multiplier_no_grams`) with `foods_last_value_format`, fixing `"Last: 11 serving"` -> `"Last: 1 serving"` while preserving `"Last: 200 g"`.
- `WorkoutsScreen.kt` (Part C): changed `SourceFilterDropdown` arrow `Icon` tint from `MaterialTheme.colorScheme.onSurfaceVariant` to `LocalContentColor.current` so the dropdown arrow inherits `Surface` content color (`onPrimaryContainer` `#FFFFFF` on `#8C2D38` in Editorial active state, matching the pill label across Classic and Editorial Light/Dark).
- `app/src/main/assets/recipes/egypt/recipes.jsonl`, `manifest.json`, `RealBundledPacksTest.kt` (Part D): fixed `"Shorbet ads (red lentil soup)"` -> `"Shorbat adas (red lentil soup)"` (`eg_lentil_soup`), bumped `egypt` `dataVersion` from `2` to `3` (`BundledImporter` / `decideBundledImportAction` updates `"BUNDLED"` rows and skips `SKIP_USER_OWNED`), and updated `RealBundledPacksTest`.

## Phase 42A — Independent "Muscle Map Look" switch (Phase 42B: Original / Studio)
Added
- `AppSettings.kt` & `BackupModels.kt`: added `enum class MuscleMapLook { ORIGINAL, STUDIO }` (default `ORIGINAL`), `muscleMapLook: StateFlow<MuscleMapLook>`, `setMuscleMapLook(...)`, SharedPreferences key `"muscle_map_look"` (invalid stored value falls back to `ORIGINAL`), and registered `"muscle_map_look"` as `Included(PrefStore.APP_SETTINGS, ..., PrefValueType.STRING)` in `BackupPreferenceRegistry`.
- `EditorialTokens.kt`, `Theme.kt`, `MainActivity.kt`, `PermissionsRationaleActivity.kt`: added `LocalMuscleMapLook` (`staticCompositionLocalOf { MuscleMapLook.ORIGINAL }`) and `MuscleMapLook.isStudio`, provided at root in `WorkoutFitnessTheme`, keeping `AppVisualTheme` / `LocalLeafTokens` completely independent.
- `SettingsViewModel.kt`, `SettingsScreen.kt`, `strings.xml`: exposed `muscleMapLook` / `setMuscleMapLook` and added the `Muscle map look` M3 segmented control (`Original` / `Studio`, `>= 48dp` targets, `maxLines = 1` + ellipsis) with helper `"Applies to the 3D model, body figure and Progress colours."` in the Appearance card.
- Pure-JVM tests: added 5 tests in `AppVisualThemeSettingsTest`, 2 in `AppVisualThemeBackupTest`, 1 in `ThemeTokensTest`, 5 in new `MuscleMapLookPaletteTest`, and 1 in `Editorial3dSessionResetTest`.
Changed
- Replaced the 11 muscle-map `LocalLeafTokens.current.isEditorial` call sites (`ProgressVolumeComponents.kt` x5, `WorkoutsScreen.kt` x3, `BodyMapFigure.kt`, `ExerciseMusclesFigure.kt`, `Muscle3dLabScreen.kt`) with `LocalMuscleMapLook.current.isStudio`; all app UI chrome remains on `LocalLeafTokens`.
- `FilamentMuscleRenderer.kt` & `Muscle3dSessionResetter.kt`: added `state.studioPalette` to `LaunchedEffect` keys so `LabHighlight` mode reacts to look switches without asset reload, and destroyed/recreated `sharedStyleInstances` on `editorialChanged` in `applyRegionStyles` so `STUDIO -> ORIGINAL` drops Studio PBR roughness/metallic parameters cleanly.

## Restyle port - Editorial UI theme + Studio 3D/2D muscle look (ported from the clone repo, phases 40A, 40B, 40D-1, 40D-2, 40C)
- Adds the Classic/Editorial app theme (Settings > Appearance, backup key app_visual_theme), Leaf fonts and OFL licences, Editorial design tokens, shared Editorial controls and card/screen sweeps.
- Adds the Editorial 3D look (clay material, studio lighting, palette), 2D figure and Progress volume-band palettes, off-thread GLB colour cache.
- Merged by hand onto main a87fb89: FilamentMuscleRenderer.kt keeps main's Muscle3dPerf instrumentation (perfFromSuffix, Trace sections) plus the Editorial changes; the clone's own Phase 38 instrumentation and test repairs were NOT ported.
- Not yet compiled or tested after the merge. Independent Original/Studio muscle-map switch comes in a later phase.

## Phase 41A — PDF Observations & Recommendations (Part 1: Engine, Models, Strings, Pure-JVM Tests)
Added
- `PdfObservationModels.kt`, `PdfFoodSuggestionsRanker.kt`, `PdfObservationsEngine.kt` (`com.example.export.domain`): pure-Kotlin observation models, `FoodSuggestionSource`, `PdfObservationTextResolver`, offline food suggestion allowlist/guard/ranker, and rules engine (zero `android.*` imports; no DAO/UI wiring in Part 1):
  - Nutrition gaps (< 70% target on `>= 5` logged days when catalog `hasData = true`, `RDA`/`AI` with non-zero target, excluded keys `water_g`/`sodium_mg`/`energy_kcal`/`protein_g`/`carbs_g`/`fat_g` and `noReferenceValue` skipped, `>= 80%` complete days via `noDataFoodNames.isEmpty()` (`MIN_COMPLETE_DAYS_RATIO = 0.80`), top 3 worst gaps + incomplete count line)
  - UL / CDRR alerts reusing Day Report semantics (`evaluateNutrient`, `evaluateSupplementUl`, `SUPPLEMENT_UL_EXEMPT_KEYS` for `folate_ug`, capped at 3)
  - Offline food suggestions: Tier 1 frequent logged -> Tier 2 custom/recipes -> Tier 3 USDA allowlist (11 FDC categories), `>= 15%` daily target in 1 serving (`"100 g"` fallback ranked after real portions within same tier), density per 100 kcal (`25 kcal` floor), non-supplement UL safety guard (`ulScope != "supplement_only"`, catching `retinol_ug` and `iodine_ug`)
  - Workout balance over `[max(rangeStart, firstWorkout), min(rangeEnd, today)]` (`>= 7` days, `>= 2` sessions, 12 major `MuscleRegion`s averaging `< 4.0` weighted sets/week, capped at 4)
  - Energy & weight trend: base fixed calorie target comparison, reverse-chronological completed-day tracker energy collector (stops after 3 consecutive `Error`s or `3,000 ms` budget), and smoothed 7-day moving average weight delta via `WeightTrendComputer` (`>= 3` entries, `>= 7`d span; weekly rate only when `>= 14`d)
- `res/values/strings.xml`: added full-sentence English observation strings, `<plurals>`, and fixed disclaimer `"Informational summary of your logged data only; not medical or dietary advice."`
- `PdfObservationsEngineTest.kt`: 25 pure-JVM unit tests (class <= 25 chars, methods <= 49 chars) including Day Report nutrient-row regression check and tone guard check
- Part 2 DAO & repositories (`FoodDao.kt`, `FoodsRepository.kt`, `RoutingFoodsRepository.kt`, `CustomFoodDao.kt`, `CustomFoodsRepository.kt`, `RecipeDao.kt`, `RecipeRepository.kt`, `DiaryDao.kt`, `DiaryRepository.kt`, `WeightEntryDao.kt`, `WeightEntryRepository.kt`): added `getTopUsdaSuggestionRows` (positive allowlist `f.category IN (:eligibleCategories) AND f.source IN ('USDA_FOUNDATION', 'USDA_SR_LEGACY')`, per-nutrient query), `getPortionsForFoodIds`, `getNonSupplementCustomFoodsSync(limit = 100)`, `getAllRecipeFoodIdsSync`, `getFrequentFoodCountsSync`, and `getAllAscSync`
- `AndroidPdfObservationTextResolver.kt` & `PdfObservationsGatherer.kt`: 1:1 Android string/plurals resolver (`export_pdf_section_observations`, 30 `export_pdf_obs_*` keys, region titles, weight units); `RoomFoodSuggestionSource` (Tier 1 90d frequent -> Tier 2 non-supplement custom/recipes -> Tier 3 per-gap allowlisted USDA on `Dispatchers.IO`); fail-soft `PdfObservationsGatherer.gatherOrNull` (rethrows `CancellationException`, returns `null` on other exceptions)
- `PdfReportModels.kt`, `PdfReportBuilder.kt`, `PdfReportPaginator.kt`, `PdfReportWriter.kt`: additive `completeDays` & supplement-only subtotal tracking in `PdfNutritionAccumulator`; final `Observations` section paginated after Muscle Volume without orphaned titles/headings, with alert color and indented suggestion lines and final disclaimer (omitted on empty exports; `<= 1` page added for 90-day range)
- `ExportDataGatherer.kt` & `AppContainer.kt`: wired optional observation dependencies into `ExportDataGatherer` (`AppContainer`) using fixed base calorie target (`appSettings.calorieTargetKcal.value`), `< today` Health Connect active calories, and full-range clamped workout sets; `CsvWriter.kt` and `CsvWriterTest.kt` unchanged
- Pure-JVM tests: added P2 real-builder regression test + 4 P5 pagination tests to `PdfReportPaginatorAndBuilderTest.kt` (18 total), created `PdfObservationsGathererTest.kt` (3 tests: fail-soft/cancellation, base target + completed tracker + smoothed weight, Tier 1-2/3 allowlist querying), and added `FoodDao` stub overrides (`getPortionsForFoodIds`, `getTopUsdaSuggestionRows`) to existing fake `FoodDao` implementations in `CustomFoodScreensAndFlowTest.kt`, `CustomFoodSupplementEditTest.kt`, `RoutingFoodsRepositoryTest.kt`, and `SupplementLoggingVmTest.kt`; Robolectric/Compose tests compile-only (not run)

## Phase 38C — Release-like build type for measuring (build config only)
Added
- `app/build.gradle.kts`: added `releaseLike` build type (`initWith(getByName("release"))`, `isDebuggable = false`, `isMinifyEnabled = false`, `isShrinkResources = false` — R8 stays deferred — `signingConfig = signingConfigs.getByName("debugConfig")` matching `buildTypes.debug` and `${rootDir}/debug.keystore`, no `applicationIdSuffix`/`versionNameSuffix`, `matchingFallbacks += listOf("release")`); existing `debug`, `release`, and `signingConfigs` left unchanged

## Phase 38B — Main-thread stack sampler (diagnostics only)
Added
- `MainThreadStackSampler.kt` (`com.example.settings.ui`): opt-in 10 ms daemon sampler capturing `Looper.getMainLooper().thread.stackTrace` only when an in-flight main-thread message is >= 15 ms, skipping idle `MessageQueue.nativePollOnce` stacks, guarded by all three conditions (`developerOptionsUnlocked`, Diagnostics recording ON, and in-memory `Stack sampler` switch ON)
- `StackSampleAggregator.kt` (`com.example.settings.ui`): pure-Kotlin (zero Android imports) stack aggregator formatting `<leaf>.<method> <- <above>.<method> <- <appFrame>.<method>:<line>` (or `"(no app frame)"`), top-5 counts (~`n x 10 ms`), leaf-package category summary (`compose`, `room/sqlite`, `classload`, `view/graphics`, `coroutines`, `filament`, `other`), and 160-char line capping
- `DiagnosticsScreen.kt`, `SettingsViewModel.kt`, `WorkoutFitnessApplication.kt`, `strings.xml`: added `@Volatile currentMessageStartUptimeMs` to `AndroidMainLooperMessageSource` (zero per-message allocations), in-memory `Stack sampler` toggle with `"Slows the app while on. Use only for measuring."` helper text, resets OFF at app start and on dev-options lock, per-switch `(sampled)` badge + summary/top-5 UI & Copy output (byte-for-byte unchanged when OFF)
- Pure-JVM tests `StackSampleAggregatorTest` (7 tests) and extended `DevOptionsLockTest` (`lockingResetsStackSamplerOff`, `samplerRequiresAllThreeConditions`)
- Part B (`FilamentMuscleRenderer.kt`, `StackSampleAggregator.kt`): appended `from=<x>` (first 3 `com.example.` frames `Class.method:line` joined with `" < "`) to `Muscle3dPerf` `HIT`, `MISS`, and `session_init` logs, gated on `TabSwitchDiagnosticsTracker.isDeveloperOptionsUnlocked` (zero `Throwable` allocation when locked, zero per-frame additions), plus `StackSampleAggregator.formatCallChain` and pure-JVM test `StackSampleAggregatorTest.formatsCallChainFirst3ExampleFrames` (now 8 tests)

## Phase 38 — Test repair and 3D attach instrumentation
Fixed
- `Muscle3dLabViewModelAndUiTest` (`Check G`): cleared `"app_settings"` prefs before rendering locked Settings, verified `settings_row_muscle_3d_lab` and `settings_row_diagnostics` absent while locked, then unlocked via `appSettings.setDeveloperOptionsUnlocked(true)` instead of 10-tap workaround
- `SubmuscleSettingsAndUiTest` (`Condition 2, 3, 4`): added `performScrollTo()` for `muscle_map_selected_chip`, `workouts_submuscle_fallback_notice`, and 3D Lab submuscle coverage lines, plus `waitUntil` guards for `fake_submuscle_viewport` and `submuscleCoverageReport != null`
- `RealAssetStubImportTest`: derived expected `0609` mediaType dynamically via `ExerciseParser.parseExerciseLine` and `assetPackReader.mediaExists` so both repo stub (`NONE`) and full asset pack (`VIDEO`/`GIF`) pass
- `StretchLegend2dComposeTest`: targeted explicit `exercise_muscles_legend_primary` and `exercise_muscles_legend_secondary` containers (`useUnmergedTree = true`) instead of ambiguous `hasAnyDescendant(hasText(...))`
- `FoodDiaryAddFlowTest`: added synchronous Room query/transaction executors, `ViewModelStore` cleanup + explicit `setMountedContent` teardown order (`unmount -> waitForIdle -> viewModelStore.clear -> db.close -> resetMain`), removed redundant inner `runBlocking`, and waited for `DiaryUiState.meals` population
Changed
- `FilamentMuscleRenderer.kt`, `Muscle3dViewport.kt`, `MainBottomBar.kt`: added process-wide `screenEntryTimesMs` (`markScreenEntered` from bottom-bar tab taps and `ResumedOnly3dViewportHost` / `onHostEntered`), moved `tab_entry_to_3d_first_frame` + `Muscle3dPerf` logging inside SwapChain-active `beginFrame/render/endFrame` (zero steady-state frame overhead), and added `android.os.Trace` sections (`Muscle3d:engine_setup`, `Muscle3d:session_init`, `Muscle3d:warm_attach`, `Muscle3d:asset_load`, `Muscle3d:destroy_swapchain`, `Muscle3d:destroy_session`, `tab_entry_to_3d_first_frame`) plus `session_init` and `warm_attach` `Muscle3dPerf` events

## Phase 37B — Show supplement note in Food Details
Added
- `FoodDetailViewModel.kt` & `FoodDetailScreen.kt`: exposed trimmed non-blank `CustomFoodEntity.note` as `FoodDetailUiState.note` (`null` if blank or non-custom) and rendered `food_detail_note` (`bodySmall`, `onSurfaceVariant`, `maxLines = 3`, `TextOverflow.Ellipsis`) beneath `food_detail_category_text` for custom foods
- Pure-JVM test `SupplementLoggingVmTest.customFoodNoteExposedOnlyWhenNonBlank` and compile-only Compose test `FoodDetailEstimateNoteTest.supplementNoteShownForCustomFoodOnly` (Robolectric/Compose tests not run)

## Phase 37 — Supplement logging fixes
Changed
- Nutrient catalog (`assets/foodsdata/nutrients.json`, `FoodDatabaseCallback.kt`, `reference_values.json`): updated B-vitamin labels to include B-numbers and common names (`Vitamin B1 (Thiamine)` through `Vitamin B12 (Cobalamin)`, including `Vitamin B7 (Biotin)` and `Vitamin B9 (Folate / Folic acid)`), appended `inositol_mg` (`"Inositol"`) and `paba_mg` (`"PABA (Para-Aminobenzoic Acid)"`) as `hasData = false` in `Vitamins`, keeping `82` `hasData = true` + `16` `hasData = false` (`98` total, `valueCount = 82`); added `inositol_mg` and `paba_mg` to `noReferenceValue` in `reference_values.json`
- Single-source-of-truth DB sync (`FoodsRepository.kt`): extracted shared `parseAndValidateNutrients` / `syncNutrientsCatalog` helpers and synced the `nutrients` table from `nutrients.json` even when `initializeDatabase()` skips a full USDA re-import (`REPLACE` without touching `food_nutrients`), skipping cleanly on corrupt/misordered JSON
- `FoodDetailViewModel.kt` & `FoodDetailScreen.kt`: defaulted new supplement logs (when prefill args are empty and a `"1 serving"` portion exists) to amount `"1"` / unit `"1 serving"` once before any user edit, and hid `calculated_grams_text` (`= X g`) for supplements
- `DayNutrientAggregator.kt`, `DiaryViewModel.kt`, `DiaryScreen.kt`, `DayReportViewModel.kt`, `DayReportScreen.kt`: extended `formatBreakdownPortion` to suppress `(X g)` for supplements and format `"1 serving"` via `R.plurals.format_serving_count` (`"1 serving"` / `"2 servings"` / `"1.5 servings"`) and non-`"1 serving"` digit-prefixed portions as `"3 × 1 capsule"`
- `CustomFoodScreen.kt` & `strings.xml`: added supplement-only helper notes under `choline_mg` (elemental choline / ~41% choline bitartrate conversion) and `folate_ug` (µg DFE / folic acid 1.7×–2.0× note)
Added
- Pure-JVM test `SupplementLoggingVmTest` covering Food Details supplement defaults, fallback behavior, prefill/edit preservation, all 6 serving formatting cases, `82 + 16 = 98` catalog validation, and DB name sync; updated `BarcodeAccuracyTest` and `CustomFoodNumericParserTest` counts (`98` total, `94` micronutrients) and `DayReportRadarWiringTest` B12/Folate labels (Robolectric and Compose tests compiled only, not run)

## Phase 36B — Tab-lag fixes (3D engine reuse)
Changed
- `Muscle3dEngineHolder` (`FilamentMuscleRenderer.kt`): added process-scoped holder retaining surface-independent Filament objects (`Engine`, `UbershaderProvider`, `AssetLoader`, `ResourceLoader`, `Renderer`, `Scene`, `View`, `Camera`, lights, and parsed `FilamentAsset`), while keeping `SurfaceView`, `SwapChain`, `UiHelper`, and `DisplayHelper` per-visit inside `FilamentMuscleSession`; added `Muscle3dPerf` (`Log.i` + `SystemClock.elapsedRealtime()`) logs for `engine_setup`, `asset_load`, `destroy_swapchain`, `destroy_rest`, `HIT`, `MISS`, and `RELEASED(<reason>)`
- `Muscle3dSessionResetController` (`Muscle3dSessionResetter.kt`): extracted deterministic per-exit reset of `attachedEntities`, Lab highlight copies, and `RegionStyled` shared materials so switching between `Workouts`, `Progress`, `ExerciseDetail`, and `3D Lab` never leaks highlights, volume bands, or hidden meshes
- `WorkoutFitnessApplication.kt`: added `onTrimMemory` release of `Muscle3dEngineHolder` at `TRIM_MEMORY_UI_HIDDEN` or higher and `>= TRIM_MEMORY_RUNNING_CRITICAL`
- `ResumedOnly3dViewportHost` (`Muscle3dViewport.kt`): on holder `MISS` (cold visit or after trim release), defers 3D viewport mount by one frame (`withFrameNanos`) over the studio-background placeholder; mounts immediately on `HIT`
- `ProgressViewModel.kt` & `AppViewModelProvider.kt`: switched `uiState` to `SharingStarted.WhileSubscribed(5_000L)` and throttled `onScreenResumed()` vitals/activity refreshes when `< 60 s` old (`Clock`), same epoch day, and same `HealthConnectGateway.getGrantedPermissions()`
Added
- Pure-JVM tests `Muscle3dResetLeakTest` and `ProgressResumeThrottleTest` covering multi-screen reset/coordinator isolation, 5s state retention, and 60s/midnight/permission/retry resume behavior (Robolectric and Compose tests compiled only, not run)

## Phase 36 — Diary/Foods UI fixes
Fixed
- `MyFoodsScreen.kt`: moved food `item.name` to its own full-width line (`maxLines = 2`, `TextOverflow.Ellipsis`) and placed `CUSTOM` / `Supplement` badges inside a compact `FlowRow` below with `maxLines = 1, softWrap = false` on all badge `Text` nodes (`CUSTOM`, `Supplement`, `Estimate`)
- `DiaryViewModel.kt` & `DiaryScreen.kt`: added `totalProteinG`, `totalCarbsG`, `totalFatG` (default `0.0`) on `MealSectionUi` derived from the existing `ServingCalculator.nutrientAmount(...)` pass and rendered `"P %1$s · C %2$s · F %3$s g"` (`meal_macros_<meal>`) under non-empty meal titles
- `DiaryScreen.kt`: added compact `diary_tracker_chip` (`Surface` with `ic_timer` + tracker active kcal or short status label) in `diary_title_header` using `uiState.energy` when status is not `OFF`

## Phase 34B — Personal-use notice and developer options
Added
- Personal-use notice card (`license_card_personal_use`) at the top of `LicensesScreen.kt` with exact copyright notice (`personal_use_notice_text`), optional empty `personal_use_contact_info` string (no placeholder shown when empty), and `"Personal use notice"` row (`settings_row_personal_use_notice`) in Settings About
- Complete attribution and license entries in `LicensesScreen.kt`: USDA FoodData Central (CC0), `free-exercise-db` (Unlicense), Exercise Media card with `gifset/manifest.json` `attributionNote` and separate `© Gym visual — https://gymvisual.com/` line, grouped third-party libraries (Jetpack Compose, AndroidX, Kotlin Coroutines, Filament, gltfio, ML Kit) with verbatim Apache License 2.0 asset (`app/src/main/assets/licenses/apache-2.0-LICENSE.txt`, 10,175 bytes from `navigation-common-2.8.9`), keeping Z-Anatomy, Open Food Facts, and `react-native-body-highlighter` cards intact
- 10-tap developer options unlock gate on `about_version_row` in `SettingsScreen.kt` (3-second window, `"N taps left"` countdown toast for remaining 1–5 taps, `"Developer options unlocked"` toast, and `"Hide developer options"` lock row) gating `settings_row_muscle_3d_lab` and `settings_row_diagnostics` via `AppSettings.developerOptionsUnlocked`
- Explicit `BackupPrefClassification.Excluded` registration for `developer_options_unlocked` in `BackupPreferenceRegistry` (`BackupModels.kt`) plus assertion in `BackupZipCodecAndValidationTest`
Fixed (Phase 34B-fix)
- Updated `license_gym_visual_author` in `strings.xml` to match `attributionNote` in `assets/exercises/gifset/manifest.json` verbatim (`"Media rights belong to the original creators; license not verified. Private personal use only; do not publish or share the APK."`)
- Disabled `TabSwitchDiagnosticsTracker.setEnabled(false)` when developer options are locked via `SettingsViewModel.setDeveloperOptionsUnlocked(false)` and on app start in `WorkoutFitnessApplication.onCreate()` when `developerOptionsUnlocked` is `false`
- Added pure-JVM test `DevOptionsLockTest.lockingDisablesDiagnosticsTracking` verifying locking developer options switches diagnostics recording off (Robolectric and Compose tests compiled only, not run)

## Phase 32B — Per-keystroke fixes (Weight Log & Targets)
Fixed
- Split `WeightLogViewModel.uiState` into a `derivedState` flow (`entries`, `profileSettings`, `_selectedRange`) and a lightweight `combine` with `_formState` and `_profilePrompt`, extracting `WeightTrendComputer` in `WeightTrendCalculator.kt` so weight/note keystrokes and form edits no longer re-run moving averages, range clipping, scale calculation, summary, or descending history sorting
- Deferred `TargetsViewModel` JSON serialization and `SharedPreferences` writes out of keystroke handlers (`onTargetValueChanged`, `onMaxValueChanged`, `onProteinValueChanged`, `onFatValueChanged`, `onCarbsValueChanged`) into in-memory `TargetsDraftState` merged live into `uiState` (preserving real-time macro totals and AMDR/carbs-below-RDA warnings)
- Added atomic synchronous `commitPendingEdits()` (clearing draft before saving, at most once per batch), `onCleared()` commit fallback, pre-flush before discrete toggles (`onCustomToggled`, `onVisibleToggled`, `setMacroMode`, `setCustomProteinEnabled`, `toggleHighlightedNutrient`), draft discard on `resetAllTargets()`, and focus-safe local text fields with IME `Done`, focus-lost, `Lifecycle.Event.ON_STOP`, and `DisposableEffect.onDispose` hooks in `TargetsScreen.kt`
Added
- Pure-JVM tests `WeightUiStateCacheTest` and `TargetsDraftCommitTest` verifying zero per-keystroke heavy trend recomputations, zero per-keystroke repository serializations, commit on Done/focus loss/leave/`onCleared`, discrete-action draft retention, and live error/warning state (Robolectric and Compose tests compiled only, not run)

## Phase 34A — Release packaging fixes
Changed
- `app/build.gradle.kts`: restricted `buildTypes.release` native ABIs via `ndk { abiFilters += "arm64-v8a" }` while keeping `debug` unfiltered and leaving `isMinifyEnabled = false`, `proguard-rules.pro`, `signingConfigs`, and `noCompress` unchanged; bumped `versionName` to `"1.0.0"` (`versionCode` stays `1`)
- `app/src/main/AndroidManifest.xml`: set `android:allowBackup="false"`, removed `android:dataExtractionRules` and `android:fullBackupContent`, and deleted `app/src/main/res/xml/backup_rules.xml` and `app/src/main/res/xml/data_extraction_rules.xml`; updated `BackupRoundTripTest` auto-backup guard (`auto backup disabled and rules files removed`)
- `app/src/main/res/values/strings.xml` & `SettingsScreen.kt`: formatted `about_app_version` as `"Version %1$s"` bound to `BuildConfig.VERSION_NAME`
- `.gitignore`: added `*.jks` and `keystore.properties` (with `.env` already present) and removed `debug.keystore` so the debug keystore stays tracked

## Phase 31A — Home-screen widget "Today"
Added
- Offline home-screen `RemoteViews` widget (`TodayWidgetProvider`, `TodayWidgetUpdater`, `TodayWidgetBuilder`) displaying today's calories eaten, calorie target, remaining/over calories, and eaten P/C/F grams with 1:1 Diary parity via `ServingCalculator.nutrientAmount`, `buildDiaryEnergy`, and orphan-food exclusion
- Single responsive widget layout (`widget_today_food_diary.xml`, 3x2 default `190x120dp`, resizable `180x120dp`–`350x220dp`) with `>= 48dp` interactive buttons, localized number formatting, API 26+ `autoSizeTextType="uniform"` for `fontScale = 1.3` and `12,345 kcal`, explicit `"Over"` label + error color when over budget, and `"Set up your profile"` fallback when profile/target are unconfigured
- System day/night theming via `values/colors.xml` and `values-night/colors.xml` (limitation: the widget follows the Android system day/night theme and does not read or follow the app's in-app Light/Dark setting)
- Zero-permission background refresh wiring: `MainActivity.onStop()`, unexported local midnight `AlarmManager.setAndAllowWhileIdle(RTC)` receiver (`TodayFoodDiaryMidnightReceiver`), reused `ReminderRescheduleReceiver` (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, active even with reminders OFF), and `updatePeriodMillis="1800000"` periodic fallback without WorkManager
- Non-backup foreground tracker cache (`LastKnownTrackerEnergyStore` / `SharedPrefsLastKnownTrackerEnergyStore` in `widget_tracker_energy_cache`, updated by `DiaryViewModel` on today's foreground refreshes and excluded from Room and `BackupPreferenceRegistry`), avoiding `READ_HEALTH_DATA_IN_BACKGROUND` and falling back to base target/remaining when tracker energy is absent or stale
- Tap navigation via Phase 30A `ReminderNavTargetHolder` (`DIARY`, `FOODS`, `PROFILE` in `ReminderNavTargetType` and `MainScreen`) with `FLAG_IMMUTABLE` PendingIntents and `savedInstanceState == null` replay guard
- Pure-JVM tests (`TodayWidgetBuilderTest`, `DiaryViewModelEnergyTest.foregroundRefreshStoresAndClearsWidgetCache`) and compile-only Robolectric `TodayWidgetUiTest`

## Phase 24 — Health Connect activity extras
Added
- Read-only Health Connect permissions (`READ_DISTANCE`, `READ_EXERCISE`, `READ_TOTAL_CALORIES_BURNED`; no `READ_EXERCISE_ROUTE`, route, speed, or elevation) in `AndroidManifest.xml`, `HealthConnectGateway.kt`, `RealHealthConnectGateway.kt`, `strings.xml`, all 6 fake gateways in tests, and `MergedManifestPermissionTest.kt`
- Pure domain and presentation layer (`ActivityExtrasDomain.kt`, `ActivityExtrasPresentation.kt`, `ActivityExtrasRepository.kt`): named unit constants (`METERS_PER_KILOMETER = 1000.0`, `METERS_PER_MILE = 1609.344`), 2-decimal `km`/`mi` formatting, 12/24h session start formatting, PackageManager + fallback source app resolution, single-origin session pick (largest total duration, no overlap merge, exact `(category, startTime, endTime)` dedup, sorted by `startTime`, max 50/day), `"Other sources hidden"` indicator, ~15 mapped exercise types plus title/`"Workout"` fallback, per-metric `<= 0` `"No data from your tracker"`, and `HealthDayCacheSupport` 60s/10m caching
- Independent `AppSettings` switches (`activity_distance_enabled`, `activity_exercise_enabled`, `activity_total_calories_enabled`, all default `true`) and `distance_unit` (`KILOMETERS` default/`MILES`) registered in `BackupPreferenceRegistry`, plus `ActivityExtrasSettingsCard` with isolated `PendingHcRequest` permission flow in `SettingsViewModel.kt`
- Read-only `ProgressActivityCard` below `ProgressVitalsCard` on `ProgressScreen` sharing `ProgressViewModel` date navigation, displaying `"Total energy burned (resting and active) as reported by your tracker"` with zero impact on `TrackerEnergyRepository`, `EnergyBalance`, calorie target, Diary, or Day Report
- Pure-JVM tests (`ActivityExtrasDomainTest`, `ActivityExtrasVmTest`, `DistanceUnitSettingsTest`, `ActivitySettingsVmTest`) and compile-only `ActivityExtrasUiTest`

## Phase 27C — 2D stretched vs secondary contrast
Fixed
- Added `stretchSecondaryFill` to `BodyMapPalette` (`BodyMapColors.kt`): `lerp(colorScheme.tertiary, colorScheme.onTertiaryContainer, 0.30f)` in Light (`#BC6309`) and `Muscle3dSecondaryColor` (`#FFD400`) in Dark, blended toward `neutralFill` with `blendArgb` at `MEDIUM` (`0.20f`) and `LOW` (`0.40f`) confidence while keeping `stretchedFill` (`Muscle3dStretchedColor`), `secondaryFill`, `selectedFill`, and `stabiliserFill` unchanged
- Added pure helpers `resolve2dSecondaryFill`, `resolveExercisePrimaryLegendColor`, and `resolveExerciseSecondaryLegendColor` in `BodyMapColors.kt` and wired them into `StaticMiniFigure` and the `ExerciseMusclesFigure.kt` legend so 2D stretch exercises draw `stretchSecondaryFill` and matching legend swatches while 3D, non-stretch 2D, `BodyMapFigure`, weekly-volume, group-filter, PDF, export, and backup stay unchanged
- Added pure-JVM tests in `MusclePaletteShadeTest` (`stretch2dDiffersFromSecondaryAllThemes`, `stretch2dBlendsAtMedAndLowWithHueKept`, `nonStretch2dSecondaryUnchanged`, `legend2dAnd3dColorsMatchRenderedMode`) and compile-only `StretchLegend2dComposeTest`

## Phase 27B — Muscle highlight roles: stabiliser tier
Added
- Optional `"t"` array parsing in `SubmuscleMap.kt` (`SubmuscleExerciseMapping.stabiliserGroupIds`), defaulting empty when missing/null and ignoring unknown group IDs inside `"t"` while failing `InvalidSchema` on non-array values
- `Muscle3dMeshStyle.STABILISER` and precedence `SELECTED > PRIMARY/STRETCHED > SECONDARY > STABILISER > NEUTRAL` in `Muscle3dStyleResolver.kt`, ignoring stabilisers when `isStretch == true`
- Shared Violet stabiliser palette tokens (`LightMuscle3dStabiliserColor = #A855F7`, `DarkMuscle3dStabiliserColor = #C084FC`, `muscle3dStabiliserColor`, `MUSCLE_3D_STABILISER_EMISSIVE_SCALE = 0.24f`) in `Color.kt`, shared by 2D (`BodyMapColors.kt`) and 3D (`Muscle3dMapToggle.kt`, `Muscle3dViewport.kt`, `FilamentMuscleRenderer.kt`) with 20%/40% estimate blending
- Exposed `stabiliserRegions`, `detailedStabiliserGroups`, and `detailedStabiliserMeshes` on `ExerciseDetailViewModel.kt`, wired into 2D `StaticMiniFigure` (fill-only without `selectedOutline`), 3D `nodeStyles` (Groups & Detailed), and `ExerciseMusclesFigure.kt` legend (`R.string.legend_stabilisers` `"Stabilisers"`, ordered after Secondary and before the estimate note, matching the active 2D/3D swatch)
- Pure-JVM tests (`MuscleHighlightRolesTest`, `MusclePaletteShadeTest`, `DetailRoleVmJvmTest`) and compile-only parser tests in `SubmuscleMapTest`

## Phase 27A — Muscle highlight roles: stretched colour & estimate shading
Added
- Pure domain module `Muscle3dHighlightRoles.kt`: single-source estimate blend constants (`ESTIMATE_BLEND_MEDIUM = 0.20f`, `ESTIMATE_BLEND_LOW = 0.40f`), `estimateBlendFraction`, alpha-preserving `blendArgb`, and pure legend state helper `resolveExerciseMuscleLegend`
- Optional `"k":"stretch"` parsing in `SubmuscleMap.kt` (`SubmuscleExerciseKind.NORMAL`/`STRETCH`, `SubmuscleExerciseMapping.isStretch`, `SubmuscleMapError.InvalidKind`) with missing `"k"` defaulting to normal
- `Muscle3dMeshStyle.STRETCHED` and shared tinted MaterialInstance slot in `Muscle3dStyleResolver.kt`, `Muscle3dViewport.kt`, and `FilamentMuscleRenderer.kt`, plus shared `Muscle3dStretchedColor` (`DarkSecondaryAccent`) and `MUSCLE_3D_STRETCHED_EMISSIVE_SCALE` in `Color.kt`
- Confidence-based estimate shading in `computeMuscle3dStylePalette` (blending `primaryArgb`/`secondaryArgb`/`stretchedArgb` toward `ModelBodyBaseColor`) and `computeBodyMapPalette` (blending `selectedFill`/`secondaryFill`/`stretchedFill` toward `neutralFill`), leaving `SELECTED` and `VOLUME_BAND_*` untouched
- Loaded `SubmuscleMap` in `ExerciseDetailViewModel` across both Detailed and Groups modes to expose `isStretchExercise` and `muscleMapConfidence`, wired to 2D `StaticMiniFigure`, 3D style resolver, and `ExerciseMusclesFigure` legend (`R.string.legend_stretched_muscles` `"Stretched"`, `R.string.legend_estimate_shading_note` `"Lighter shade = estimated"`)
- Pure-JVM tests (`MuscleHighlightRolesTest`, `MusclePaletteShadeTest`, `DetailRoleVmJvmTest`) and compile-only parser tests in `SubmuscleMapTest`

## Phase 19B — Media audit after GIF-to-MP4 switch & failure visibility
Fixed
- Isolated `NoMediaPlaceholder()` (`"No animation available"`, tag `exercise_no_media_placeholder`) strictly to `mediaType == "NONE"` or empty `mediaList` in `ExerciseDetailScreen.kt`; replaced silent playback/decode error fallbacks across `VideoMediaDisplay`, `GIF`, `GIF` pre-API-28 fallback, and `PHOTOS` with `MediaLoadErrorPlaceholder()` (tag `exercise_media_error_placeholder`) showing generic `strings.xml` title and hint lines (`exercise_media_error_title`, `exercise_media_error_hint`) without filenames or internal codes
- Moved legacy `GIF` pre-API-28 decode out of composition (`remember`) into `LaunchedEffect(assetPath, ioDispatcher)` and gated `"ExerciseMedia"` Logcat logging in `LaunchedEffect`/callbacks with per-visit `(key, file)` deduplication matching `key=<exerciseKey> file=<name> reason=<...>`
- Updated `ExerciseThumbnailView` (`WorkoutsScreen.kt`) keys to include `packFolder` and `mediaFolder` and pass `exercise.key`
Added
- Pure failure-classification & log-formatting helpers in `ExerciseMediaKind.kt` (`EXERCISE_MEDIA_LOG_TAG`, `classifyMediaThrowableReason`, `formatMediaPlayerErrorReason`, `formatMediaFailureLog`) and structured reason + injected logger callbacks in `VideoPlaybackAdapter.kt` without direct `android.util.Log` calls
- Injectable `VideoFrameSource` (`RealVideoFrameSource`), ordered frame-time attempts (`0L, OPTION_CLOSEST_SYNC` then `-1L`), pure `extractVideoFrameWithFallback`, and deduplicated injected logger in `ThumbnailCache.kt`
- Pure-JVM tests (`ExMediaFailureJvmTest` [2], `ThumbnailFallbackJvmTest` [6], `VideoPlaybackAdapterTest` [+3], `MediaKindTest` [11], all passed), compile-only Robolectric `ExMediaPipelineTest` [5] using `FakeAssetPackReader` + `FakeExerciseDao` (Robolectric needed for `org.json` in untouched `ExerciseImporter`), and updated compile-only `ExerciseMediaLayoutTest`

## Phase 30A — Offline local reminders (Meal logging, Weigh-in, Workout)
Added
- Offline, local reminder scheduling via inexact `AlarmManager.setAndAllowWhileIdle` across 3 OS notification channels (`Meals`, `Weigh-in`, `Workouts`), generic notification copy (zero numbers/macros/weight/health data), unique request codes (`3001..3006`), and `FLAG_IMMUTABLE`
- Pure domain module `RemindersDomain.kt`: `ReminderId`, `RemindersConfig` with defaults (Breakfast 08:30, Lunch 13:30, Dinner 19:30, Snack 16:30, Weigh-in Monday 08:00, Workout Mon/Wed/Fri 18:00, all default OFF), safe `RemindersCodec` with per-field fallback on garbage input, DST-safe `nextTrigger` calculator handling spring-forward gaps and fall-back overlaps, and `ReminderNavTargetHolder`
- `RemindersSettingsCard`: master switch, Doze and aggressive OEM battery restriction explanation text, Android 13+ `POST_NOTIFICATIONS` permission banner with grant/settings CTA, 6 reminder rows with `>= 48.dp` touch targets, Material 3 `TimePicker` dialog respecting `DateFormat.is24HourFormat`, weekday chip selectors, and TalkBack descriptions
- `ReminderReceiver` with `goAsync()` 4s IO timeout, smart skip on already logged today (meals via `DiaryRepository.getEntriesForDateAndMealSync` and workout via `WorkoutLogRepository.countSessionsInRange`), and guaranteed `finally` rescheduling
- `ReminderRescheduleReceiver` handling `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, and `TIMEZONE_CHANGED`, plus startup reschedule in `WorkoutFitnessApplication.onCreate()`
- Navigation wiring in `MainActivity` (`singleTop` with `savedInstanceState != null` replay guard) and `MainScreen` (`consume()` exactly once; workout tap navigates directly to today's `Screen.Workout` with zero modification to `appSettings.workoutsTabMode`)
- Backup/restore registration in `BackupPreferenceRegistry` as `Included(PrefStore.APP_SETTINGS, "reminders_config", PrefValueType.STRING)`
- Pure-JVM tests (`RemindersDomainTest`, `RemindersCodecTest`, `RemindersSchedulerTest`, `SettingsRemindersVmTest`, updated `MergedManifestPermissionTest`, `BackupZipCodecAndValidationTest`) and compile-only `RemindersSettingsUiTest`

## Phase 23C-TEST — Fix 3 Robolectric layout test assertions
Fixed (test-only, zero production changes)
- `DayReportEnergyLayoutTest`: replaced hardcoded energy strings in `switchOnShowsPrimaryText` and `portrait320dpScale2WrapsWithoutClipping` with `RuntimeEnvironment.getApplication().getString(...)` against `R.string.tracker_energy_diary_extra_room` and `R.string.tracker_energy_diary_dynamic_budget`
- `ProgressVitalsUiTest`: added `useUnmergedTree = true` to every in-card finder, added `verticalScroll(rememberScrollState())` on test containers so `performScrollTo()` works before visibility checks, and resolved `R.string.vitals_progress_not_shared` via resources
- `WorkoutPrBadgeLayoutTest.prBadgePresentOnRecordBreakingSet`: replaced `.assertTextEquals("PR")` on merged `Surface` node `set_pr_badge_2` with resource-derived `ContentDescription` checks (`R.string.workout_pr_accessibility_desc`, `R.string.workout_pr_type_heaviest`) and unmerged text check (`R.string.workout_pr_badge_label`)

## Phase 23B — Sleep & vitals card on Progress screen
Added
- Pure presentation & accessibility mapper `VitalsPresentation.kt`: `MAX_VITALS_LOOKBACK_DAYS = 30`, `MAX_DISPLAYED_RAW_READINGS = 3`, canonical-to-display conversions (°C/°F, mg/dL/mmol/L), static verified package-name lookup (`Google Fit`, `Samsung Health`, `Fitbit`, `Garmin Connect`, `Oura`, `Withings`, `Mi Fitness`, `Zepp`, `Health Connect`, raw-package fallback), `multipleSources` indicator, `distributeSleepSegmentWidths` zero/NaN/min-width/320dp-safe geometry, and subtraction of `failedMetrics` from `missingMetrics`
- `VitalsTempUnit` (`CELSIUS` default, `FAHRENHEIT`) and `VitalsGlucoseUnit` (`MG_DL` default, `MMOL_L`) in `AppSettings`, registered as `Included` (`STRING`) in `BackupPreferenceRegistry`, exposed on `SettingsViewModel`, and rendered as `>= 48.dp` `Role.RadioButton` selectors in `VitalsSettingsCard`
- Completely isolated `val vitalsState: StateFlow<ProgressVitalsUiState>` on `ProgressViewModel` (keeping `ProgressUiState` & `uiState` unchanged), appending `vitalsRepository` as last param (`NoOpVitalsRepository` default, wired in `AppViewModelProvider`), bounded 30-day nav with midnight rollover (follows Today or keeps pinned past day), job cancellation on day switch, and `CancellationException` rethrow
- `ProgressVitalsCard` placed directly under `ProgressHeader` on `ProgressScreen` (landscape & portrait; not composed when switch OFF; `NeedsPermission`/`UPDATE_REQUIRED` Settings button wired in `MainScreen`; separated outlined Sleep `Canvas` bar + stage text; neutral M3 tokens; missing/failed lines alongside loaded metrics; merged TalkBack descriptions; fixed non-medical footnote)
- Pure-JVM tests (`VitalsPresTest`, `ProgressVitalsVmTest`, `VitalsUnitSettingsTest`, `BackupZipCodecAndValidationTest`) and compile-only Robolectric/Compose UI tests (`ProgressVitalsUiTest`, updated `VitalsSettingsUiTest`)

## Phase 23A — Vitals and sleep from Health Connect (data layer, permissions & Settings switch)
Added
- Manifest read permissions for all 9 Health Connect sleep and vitals types (`READ_SLEEP`, `READ_HEART_RATE`, `READ_RESTING_HEART_RATE`, `READ_HEART_RATE_VARIABILITY`, `READ_OXYGEN_SATURATION`, `READ_RESPIRATORY_RATE`, `READ_BODY_TEMPERATURE`, `READ_BLOOD_PRESSURE`, `READ_BLOOD_GLUCOSE`) and updated `PermissionsRationaleActivity` / `HealthConnectScreen` copy
- Pure domain module `VitalsDomain.kt`: single-origin-per-metric selection (`sourcePackage` + `multipleSources`, largest asleep total for Sleep with consistent stage/bed/wake times, most recent origin for scalar vitals and HR latest), `MAX_VITALS_SAMPLES_PER_DAY = 5000`, `MAX_RAW_VITALS_READINGS_PER_DAY = 20`, canonical-only units with `celsiusToFahrenheit`/`mgPerDlToMmolPerL` helpers, DST-safe sleep attribution (`LIGHT + DEEP + REM + SLEEPING`; `UNKNOWN` excluded), and defensive plausibility bounds
- `HealthDayCacheSupport` shared DST-aware local-day window and `60 s / 10 min` TTL freshness helper reused by both `DefaultTrackerEnergyRepository` and new `DefaultVitalsRepository` (zero DB/backup storage for measurements)
- `RealHealthConnectGateway.readSleepAndVitals` paginated newest-first (`ascendingOrder = false`) with per-type error isolation and `HeartRateRecord` aggregate support
- Settings **"Sleep & vitals"** card (`VitalsSettingsCard`, `SettingsViewModel`, `vitals_data_enabled` backed up as `Included` in `BackupPreferenceRegistry`) with repeated-denial Open Health Connect flow
- Pure-JVM tests (`HealthDayWindowTest`, `VitalsDomainTest`, `VitalsRepositoryTest`, `SettingsVitalsVmTest`, updated `MergedManifestPermissionTest`) and compile-only `VitalsSettingsUiTest`

## Phase 22B — Exercise progress chart & PR badge on logged sets
Added
- Pure chart & badge functions in `PersonalRecords.kt`: `prBadgesForExercise` ($O(N)$ single-pass with per-type baseline enforcement — first-ever set and first set of a new category receive no PR badge), `computeExerciseProgressChart` (e1RM -> heaviest weight -> bodyweight reps, 30-session cap, skips sessions missing the metric, hidden under 2 points), and `computeProgressChartScale` (safe equal-value & NaN handling)
- `ExerciseProgressChartCard` (`ExerciseProgressChart.kt`) using `drawWithCache` + `onDrawBehind`, MaterialTheme dynamic colors, formatted user-unit min/max & first/last dates, and TalkBack summary semantics, shown under `ExerciseRecordsCard` on `ExerciseDetailScreen`
- Active workout PR badges on `WorkoutScreen` rendered in a separate full-width wrapping row below each `SetRowView` input row (leaving input field widths untouched), fed by `WorkoutViewModel` (`ioDispatcher`, `.debounce(150L)`, `.flowOn(ioDispatcher)`, `.onStart { emit(emptyMap()) }`, `.distinctUntilChanged()`)
- Pure-JVM tests (`PersonalRecordsChartTest`, `PersonalRecordsBadgeTest`, `PrVmDefaultFlowTest`) and Robolectric/Compose layout tests (`ExerciseChartLayoutTest`, `WorkoutPrBadgeLayoutTest`, compile-only)
Fixed
- Fixed Phase 22A `WorkoutLogRepository.observeSetHistoryForExercise` default return from `emptyFlow()` to `flowOf(emptyList())` so callers combining on a fake/unimplemented repository still emit

## Phase 22A — Personal records (PRs) and estimated 1RM
Added
- Pure domain module `PersonalRecords.kt` (`LoggedSet`, `PersonalRecordType`, `PersonalRecordEntry`, `ExercisePersonalRecords`, `calculateEstimated1Rm`, `computeExercisePersonalRecords`, and `prDetection` for Phase 22B) with Epley formula (`weight * (1 + reps / 30)` for `weight > 0` and `1 <= reps <= 12`), chronological earliest tie-breaking, weighted vs bodyweight separation, and NaN/negative/zero-rep guards
- Read-only indexed query `WorkoutLogDao.observeSetHistoryForExercise(exerciseKey)` returning `Flow<List<LoggedExerciseSetHistory>>` mapped to domain `LoggedSet` via `LoggedExerciseSetHistory.toLoggedSet()` in `WorkoutLogRepository` (no schema change)
- `ExerciseDetailViewModel` reactive personal records & `WeightUnit` state wired via `AppViewModelProvider`, plus `ExerciseRecordsCard` on `ExerciseDetailScreen` (hidden when no valid logged sets exist)
- Pure-JVM `PersonalRecordsTest` (19 tests) and Robolectric/Compose `ExerciseRecordsLayoutTest` (3 tests, compile-only)

## Phase 20B-2B — Tracker energy on the Day Report
Added
- `DayReportUiState.energy` (`DiaryEnergyUi? = null`) and `DayReportViewModel` tracker integration (`trackerEnergyRepository` as last constructor param with `NoOpTrackerEnergyRepository` default, `AppViewModelProvider` wired, `onScreenResumed()` refresh)
- Separate lightweight second `combine` in `DayReportViewModel` computing `buildDiaryEnergy(...)` from `baseReportState` and tracker settings/state so tracker updates never recompute food/nutrient/radar aggregation
- Reused `DiaryEnergyLine` in `DayReportScreen` inside `day_report_summary_card` (visible only when non-empty and tracker switch is ON) plus `LocalLifecycleOwner` `ON_RESUME` observer
- Pure-JVM `DayReportEnergyVmTest` (11 tests) and Robolectric/Compose `DayReportEnergyLayoutTest` (3 tests, compile-only)

## Phase 18C-DATA — Bundled recipes pack data verification
Added
- Real bundled recipe packs on disk (`egypt` `dataVersion: 2` with 30 dishes, `algeria` `dataVersion: 1` with 27 dishes)
- Pure-JVM `RealBundledPacksTest` verifying dynamic pack discovery, manifest versions, clean JSONL parsing, unique cross-pack keys and prefixes (`eg_`/`dz_`), USDA `foodId` pattern, no duplicate ingredients per recipe, and servings in `1..100`

## Phase 20B-2A-TEST2 — Fix `DiaryEnergyLayoutTest` (unmerged tree)
Fixed
- Updated all `onNodeWithTag` finders inside `diary_summary_card` in `DiaryEnergyLayoutTest` to use `useUnmergedTree = true` because `diary_summary_card` is a `.clickable` container that merges semantics tree descendants.

## Phase 20B-2A-TEST — Fix `DiaryEnergyLayoutTest`
Fixed
- Added `performScrollTo()` before `assertIsDisplayed()` in `assertEnergyLineFits` and annotated all 8 `DiaryEnergyLayoutTest` test methods with matching Robolectric `@Config(qualifiers = ...)` (`w320dp-h640dp` / `w640dp-h320dp`)
- Added detailed diagnostic try/catch wrapper on `diary_energy_line` visibility assertion capturing unclipped bounds in root for debugging

## Phase 20B-2A-FIX — Derived target rule for Diary energy
Fixed
- `buildDiaryEnergy` now treats a target as derived only when `profileSaved && abs(configuredTargetKcal - calculateDailyTarget(profile).dailyTargetKcal) < 1.0`; derived targets subtract `activityKcal` and base Dynamic Budget on `calculateDailyTarget(profileForTrackerBaseline(profile)).dailyTargetKcal` (falling back to `(configured - alreadyInTarget).coerceAtLeast(0)` if null/non-finite), whereas custom targets and unsaved profiles set `alreadyInTargetKcal = 0.0` and `baseDynamicBudgetKcal = configuredTargetKcal`
Added
- Pure-JVM tests covering custom vs derived targets, exact `1.0` kcal boundary, `ActivityLevel.CUSTOM`, `profileSaved = false` matching computed target, baseline recomputation parity, NaN tracker fallback, and ViewModel custom-target/mode-switch behavior (`DiaryEnergyBuilderTest`, `DiaryViewModelEnergyTest`)

## Phase 20B-2A — Energy balance, part 2a
Added
- `TrackerEnergyMode` (`EXTRA_ROOM` default, `DYNAMIC_BUDGET`) in `AppSettings`, `SettingsViewModel`, and `BackupPreferenceRegistry` (`tracker_energy_mode`, `STRING`)
- Settings "Tracker activity" mode radio group (`Extra room` / `Dynamic budget`, visible & disabled with explicit state descriptions when switch OFF) plus accuracy and custom-target disclaimer note
- Pure `DiaryEnergy.kt` (`DiaryEnergyStatus`, `DiaryEnergyUi`, `buildDiaryEnergy(...)`) and `CalorieRingCanvas` pure `ringBudgetState(...)` + additive `extraRoomKcal` parameter
- `DiaryViewModel` tracker collector, `onScreenResumed()`, additive `DiaryUiState` energy & ring fields (`AppViewModelProvider` wired), and `DiaryEnergyLine` in stacked and side-by-side Diary layouts
Fixed
- `DefaultTrackerEnergyRepository` now records day-window completeness (`complete = (windowEnd == nextDayStart)`) so incomplete-day entries re-fetch after 60 s across midnight instead of inheriting 10-minute past-day TTL
- `CalorieRingCanvas` uses `targetCalories + extraRoomKcal` for over-budget status/color and left/over center text while keeping arc proportion against `targetCalories`
Notes
- Day Report energy lines: part 2b pending
- Tests needing Android Studio run: `DiaryEnergyLayoutTest`, `TrackerSettingsUiTest`

## Phase 20B — Energy balance, part 1
Added
- Gateway aggregate method `HealthConnectGateway.readActiveCaloriesKcal(startTime, endTime)` implemented in `RealHealthConnectGateway` over `[startTime, endTime)` for `ACTIVE_CALORIES_TOTAL`
- Setting `tracker_energy_enabled` (default `false`) in `AppSettings` and `SettingsViewModel`, registered as included `BOOLEAN` in `BackupPreferenceRegistry`
- `TrackerEnergyRepository` (`DefaultTrackerEnergyRepository`) with `Disabled`/`Unavailable`/`NoPermission`/`NoData`/`Value`/`Error` states, DST-safe day windows from injected `Clock` & `ZoneId`, `Mutex`-protected cache (60 s today, 10 min past days, `forceRefresh` bypass; only `Value`/`NoData` cached)
- Pure domain functions in `EnergyBalance.kt`: `computeDayEnergy`, `profileForTrackerBaseline`, `needsNoActivityBaseline`
- Settings "Tracker activity" card placed directly below the Data / Export card (adjacent to Health Connect), with switch, explanation, and "Open Health Connect" button
Notes
- No Diary UI yet; part 2 pending
- Tests needing Android Studio run: `TrackerSettingsUiTest`

## Phase 21A — App icon switcher
Added
- App icon switcher card in Settings with 2 selectable adaptive icon packs: **Flat flex** (`#000000`, default) and **Sculpted flex** (`#0D1117`)
- Data-driven `LauncherIconOption`, `LAUNCHER_ICON_OPTIONS`, `LauncherIconManager`, `NoOpLauncherIconManager`, `DefaultLauncherIconManager`, and pure-Kotlin `resolveCurrentLauncherIcon`
- Circular vector foreground-over-background icon previews, `Role.RadioButton` `selectableGroup` tiles with selection badge, wrapping labels, and error feedback on switch failure
Changed
- `AndroidManifest.xml` moved `MAIN`/`LAUNCHER` intent-filter off `.MainActivity` onto `.MainActivityAliasA` (`enabled="true"`, `@mipmap/ic_launcher_a`) and `.MainActivityAliasB` (`enabled="false"`, `@mipmap/ic_launcher_b`)
- Moved Play Store 512px PNGs into `docs/app_icons/` (`pack_a_playstore_512.png`, `pack_b_playstore_512.png`) and deleted obsolete default `ic_launcher` assets and `app/src/main/res/icon_packs/`
Technical
- Added `ic_launcher_colors.xml`, `ic_launcher_a_foreground`/`monochrome`, `ic_launcher_b_foreground`/`monochrome`, `mipmap-anydpi-v26/ic_launcher_{a,b}{,_round}.xml`
- Icon choice is stored strictly in Android component enabled states (`PackageManager.setComponentEnabledSetting(..., DONT_KILL_APP)` resolving alias names against namespace `com.example`); no preferences or backup schema keys were added
- User note: After installing, a home-screen shortcut created from the old icon may stop working; remove it and add the app again.
- Fixed: LauncherIconManifestTest compared all aliases instead of launcher aliases
- Tests needing Android Studio run: `LauncherIconSettingsUiTest`, `LauncherIconManifestTest`

## Phase 20A — Rest timer
Added
- In-app rest timer on Workout with auto-start when logging sets, manual header timer button, bottom bar (`m:ss`, `-15`, `+15`, `Skip`), and `Rest over` / `Dismiss` state
- Rest timer settings card (`Auto-start after set`, `Default duration` `-15`/`+15` stepper from 15 to 600 s defaulting to 90 s, `Vibrate when finished`)
- One-shot vibration alert when a running timer finishes while the app is resumed (gated via `VIBRATE` permission)
Fixed
- Vibration now also fires when another tab or screen is open
- Add-set failures are logged
- `RestTimerBarLayoutTest` (single `setContent` per test, real tags, touch-target assertion); timer button now explicit 48 dp
Technical
- Added `TimeSource`, `RestTimerState`, `RestTimerController`, `RestTimerVibrator`, `RestTimerBar`, `RestTimerAlertHost`, and `ic_timer`
- Updated `AppSettings`, `BackupPreferenceRegistry`, `SettingsViewModel`, `SettingsScreen`, `WorkoutViewModel`, `WorkoutScreen`, `MainScreen`, `AppContainer`, `AppViewModelProvider`, `strings.xml`, and `AndroidManifest.xml`
- Added settings keys: `rest_timer_auto_start`, `rest_timer_default_seconds`, `rest_timer_vibrate`
- Added normal `android.permission.VIBRATE` permission
- Timer state is in-memory only, lost on process death
- Tests needing Android Studio run: `RestTimerBarLayoutTest`, `RestTimerSettingsUiTest`, `MergedManifestPermissionTest`, `BackupZipCodecAndValidationTest`

## Phase 18D — Test repair
Fixed
- Stale schema-version assertions replaced with dynamic exported-schema lookup
- Recipe editor now scrolls newly added off-screen ingredients into view before focusing their grams field
- `SavedMealsLayoutTest` and `MyFoodsEstimateLabelTest` assertions repaired
Technical
- Unit-test JVM configured with 2 GB heap and `forkEvery = 200`

## Phase 18C — Bundled recipes (labels)
Added
- An "Estimate" label on ready-made dishes in My foods
- An explanation under the title on Food detail
- A notice in the recipe editor when you edit a ready-made dish
Technical
- `observeEstimateFoodIds`, `LoadedRecipe` `source` and `isEstimate`

## Phase 18C — Bundled recipes (loader)
Added
- The app can import a bundled pack of ready-made dishes, marked as estimates, on startup (no dishes included yet)
Changed
- Editing a bundled dish makes it your own recipe
Fixed
- The recipe editor no longer crashes if loading a recipe fails
- A recipe save that fails before writing now shows the save-failed message
Technical
- `bundled_recipe_log` table, `CustomFoodDatabase` v4 to v5, and backup accepts v4 and v5

## Phase 18B — Recipes (editor)
Added
- Create recipe from My foods
- Ingredient picker with search
- Live nutrition preview (servings, cooked weight)
- Edit an existing recipe with a warning that past diary entries change
Changed
- Edit on a recipe opens the recipe editor (My foods and Food detail)
Fixed
- Deleting a recipe never deletes a normal custom food
- A failed recipe save now shows a clear message and leaves nothing half-saved
Technical
- Added `observeRecipeFoodIds` and `SaveFailed` result

## Phase 18B — Recipes (data layer)
Added
- `recipes` and `recipe_ingredients` tables in `CustomFoodDatabase`
- Recipe calculator and recipe validation rules
- Recipe repository for atomic create, load, update, and delete operations
Changed
- `CustomFoodDatabase` migrated from schema v3 to v4
- Backup restore engine accepts and validates historical v3 `custom_foods.db` archives
Fixed
- Exercise video display keys `BoxWithConstraints` by `assetPath` so `TextureView` recreates cleanly across video changes
Technical
- Exported `CustomFoodDatabase` schema v4 JSON and added `KNOWN_CUSTOM_FOOD_DB_SCHEMA_HASHES` (v1–v4)

## Phase 19A — Exercise media formats
Added
- Exercise demos can now be GIF, animated WebP or MP4 (silent looping video), mixed in the same set
- MP4 exercises show a first-frame thumbnail in the exercise list
Technical
- No schema change; MP4 assets are stored uncompressed; docs/EXERCISE_MEDIA.md explains how to add media

## Phase 18A — Saved meals
Added
- Save any logged meal as a named saved meal from the meal menu
- Add a saved meal to any meal on any day in one tap, with Undo
- Rename and delete saved meals; each shows its item count and calories
Technical
- UserDatabase schema 4 to 5 (saved_meals, saved_meal_items); backup and restore cover v4 and v5

## Phase 17A — Text cleanup
Changed
- All remaining on-screen texts moved into translatable resources (no visible change)
Fixed
- Percent sign and spacing in macro labels, step numbers and diagnostics text
Technical
- Diagnostics texts marked non-translatable; neutral dash placeholder keys added

## Phase 16B — Nutrition trends
Added
- Nutrition trends screen with 7-day and 30-day averages (today not counted)
- Daily calorie bar chart with a target line when a target exists
- Average protein, carbs and fat with a macro split bar
- Average fiber, with how many days had fiber data
- Entry row on the Progress tab
Technical
- No schema change; 50 new tests

## Phase 16A — Body weight log and trend
Added
- Body weight log: one entry per day, edit, delete with undo
- 7-day moving-average trend chart with 30d, 90d, and All views
- Card on the Progress tab with 7-day change indicator
- Optional update of profile body weight and calorie target
Technical
- Room schema 3 to 4 migration adding weight_entries table
- 51 new tests covering upsert, smoothing, migration, and export

## Phase 15B — Recent and frequent foods
Added
- Recent and frequent food suggestions when logging meals
- Copy meal and copy whole day features
Technical
- Room queries for recent and frequent foods; 0 schema change

## Phase 15A — Backup and restore
Added
- Full zip backup and restore of app data
- Validation and integrity checks for imported backups
Technical
- Zip archive codec, manifest hash validation, and schema migration checks

## Phase 14E — Tab-switch diagnostics
Added
- Developer tab-switch performance diagnostics screen
Technical
- Frame time and jank tracking during navigation

## Phase 14B — Muscle tap feedback
Added
- Emissive glow and visual feedback for tapped muscle regions on Progress body map
Technical
- Tuning constant for selected volume band emissive boost

## Phase 14A — Health Connect
Added
- Health Connect read-only status and integration toggle
Technical
- Health Connect permission checks and availability detection

## Phase 13A — Data export
Added
- CSV export for diary food logs and workout history
Technical
- Pure CSV formatters with localized number and date formats

## Phase 12H — Diagnostics and stability
Added
- Diagnostics dashboard and stability improvements
Technical
- Internal performance metrics and stability monitoring
