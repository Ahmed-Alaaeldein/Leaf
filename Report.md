# Phase 57E Report — Fix Exercise Animation Test Screen

## Summary
- Added `"exercise_animation_test"` to `SURFACE_VIEW_ROUTES` in `GlassTierResolver.kt` (no other change in that file).
- Extracted pure-Kotlin camera state and math (`ExerciseAnimCameraState`, `ExerciseAnimEyePosition`, `ExerciseAnimCameraMath`) into `ExerciseAnimationTestLogic.kt`.
- Updated `ExerciseAnimationTestScreen.kt`:
  - Reads `LocalMuscle3dUseTextureView.current`; creates `TextureView(context)` when true or `SurfaceView(context)` when false inside `remember(useTextureView)`.
  - Constructs `ModelViewer(tv, manipulator = null)` or `ModelViewer(sv, manipulator = null)` and removes `setOnTouchListener(mv)`.
  - Wraps `AndroidView` in `key(viewportView)` and uses `viewportView` / `modelViewer` for `LaunchedEffect`, `DisposableEffect`, `isAttachedToWindow`, and rendering.
  - Resets `isLoading`, `loadFailed`, `animationNames`, `selectedAnimIndex`, `selectedDurationSec`, `matchedMeshCount`, `totalMeshCount`, `loadTimeMs`, and `animTimeRef[0]` inside `LaunchedEffect(modelViewer)` when reloading on a new `ModelViewer`.
  - Calls `modelViewer.transformToUnitCube(Float3(0f, 0f, 0f))` and applies `camera.lookAt(...)` after load and after every gesture using `ExerciseAnimCameraMath.computeEyePosition`.
  - Installs custom touch gesture handling matching `FilamentMuscleRenderer.kt:988-1110` (one-finger orbit, pinch zoom ignoring non-finite/`<= 0f` factors, two-finger pan via `Muscle3dPanMath.applyScreenPan` with `fovYDegrees = 46.4` and `modelHalfExtents = PanHalfExtents(1.0, 1.0, 1.0)`, double-tap reset, `requestDisallowInterceptTouchEvent`, returning `true`, no tap-to-pick).
  - Moves the viewport `Box` outside any scrolling container: `weight(0.6f)` viewport above a `weight(0.4f).verticalScroll(...)` controls `Column`, preserving all existing test tags and strings.
- Added unit tests in `GlassTierResolverTest.kt` and `ExerciseAnimationTestLogicTest.kt`.
- Added `## Phase 57E` entry to `CHANGELOG.md`.

## Files Changed
- `app/src/main/java/com/example/ui/glass/GlassTierResolver.kt`
- `app/src/main/java/com/example/muscle3d/ui/ExerciseAnimationTestLogic.kt`
- `app/src/main/java/com/example/muscle3d/ui/ExerciseAnimationTestScreen.kt`
- `app/src/test/java/com/example/ui/glass/GlassTierResolverTest.kt`
- `app/src/test/java/com/example/muscle3d/ui/ExerciseAnimationTestLogicTest.kt`
- `CHANGELOG.md`
- `Report.md`

## Raw Command Output

### 1. `./gradlew :app:compileDebugKotlin --no-configuration-cache`
Exit code: `0`

```text
> Task :app:preBuild UP-TO-DATE> Task :app:preDebugBuild UP-TO-DATE> Task :app:generateDebugBuildConfig UP-TO-DATE> Task :app:generateDebugResources UP-TO-DATE> Task :app:packageDebugResources UP-TO-DATE> Task :app:processDebugNavigationResources UP-TO-DATE> Task :app:parseDebugLocalResources UP-TO-DATE> Task :app:generateDebugRFile UP-TO-DATE> Task :app:kspDebugKotlin> Task :app:compileDebugKotlin UP-TO-DATEBUILD SUCCESSFUL in 10s8 actionable tasks: 1 executed, 7 up-to-date
```

Verified compiled output classes in `app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes/com/example/muscle3d/ui/` (compiled prior to the command returning `UP-TO-DATE` after the edits were saved):
- `AnimTestViewportHolder.class`
- `ExerciseAnimCameraMath.class`
- `ExerciseAnimCameraState.class`
- `ExerciseAnimEyePosition.class`
- `ExerciseAnimationTestScreenKt$attachCameraGestures$gestureDetector$1.class`
- `ExerciseAnimationTestScreenKt$attachCameraGestures$scaleDetector$1.class`

Note: `ModelViewer(tv, manipulator = null)` and `ModelViewer(sv, manipulator = null)` compiled cleanly against Filament `1.70.2`.

### 2. `./gradlew :app:testDebugUnitTest --tests "com.example.ui.glass.GlassTierResolverTest" --tests "com.example.ui.MainBottomBarGlassTierTest" --tests "com.example.muscle3d.ui.ExerciseAnimationTestLogicTest" --tests "com.example.ui.ArabicStringsParityTest" --no-configuration-cache --console=plain`
Exit code: `0`

```text
> Task :app:preBuild UP-TO-DATE> Task :app:preDebugBuild UP-TO-DATE> Task :app:generateDebugBuildConfig UP-TO-DATE> Task :app:generateDebugResources UP-TO-DATE> Task :app:packageDebugResources UP-TO-DATE> Task :app:processDebugNavigationResources UP-TO-DATE> Task :app:parseDebugLocalResources UP-TO-DATE> Task :app:generateDebugRFile UP-TO-DATE> Task :app:kspDebugKotlin UP-TO-DATE> Task :app:compileDebugKotlin UP-TO-DATE> Task :app:javaPreCompileDebug UP-TO-DATE> Task :app:compileDebugJavaWithJavac UP-TO-DATE> Task :app:checkDebugAarMetadata UP-TO-DATE> Task :app:mapDebugSourceSetPaths UP-TO-DATE> Task :app:compileDebugNavigationResources UP-TO-DATE> Task :app:mergeDebugResources UP-TO-DATE> Task :app:createDebugCompatibleScreenManifests UP-TO-DATE> Task :app:extractDeepLinksDebug UP-TO-DATE> Task :app:processDebugMainManifest UP-TO-DATE> Task :app:processDebugManifest UP-TO-DATE> Task :app:processDebugManifestForPackage UP-TO-DATE> Task :app:processDebugResources UP-TO-DATE> Task :app:preDebugUnitTestBuild UP-TO-DATE> Task :app:generateDebugAssets UP-TO-DATE> Task :app:javaPreCompileDebugUnitTest> Task :app:mergeDebugAssets UP-TO-DATE> Task :app:packageDebugUnitTestForUnitTest> Task :app:bundleDebugClassesToCompileJar> Task :app:bundleDebugClassesToRuntimeJar> Task :app:processDebugUnitTestManifest> Task :app:generateDebugUnitTestConfig> Task :app:processDebugJavaRes UP-TO-DATE> Task :app:kspDebugUnitTestKotlin> Task :app:compileDebugUnitTestKotlinw: file:///app/applet/app/src/test/java/com/example/safety/SafetyNotesParserAndAssetTest.kt:60:88 Java type mismatch: inferred type is 'String?', but 'String' was expected.w: file:///app/applet/app/src/test/java/com/example/safety/SafetyNotesParserAndAssetTest.kt:131:67 Java type mismatch: inferred type is 'String?', but 'String' was expected.w: file:///app/applet/app/src/test/java/com/example/safety/SafetyNotesParserAndAssetTest.kt:137:64 Java type mismatch: inferred type is 'String?', but 'String' was expected.w: file:///app/applet/app/src/test/java/com/example/safety/SafetyNotesParserAndAssetTest.kt:143:68 Java type mismatch: inferred type is 'String?', but 'String' was expected.w: file:///app/applet/app/src/test/java/com/example/safety/ui/SafetyScreensUiTest.kt:325:51 The corresponding parameter in the supertype 'FoodsRepository' is named 'foodIds'. This may cause problems when calling this function with named arguments.w: file:///app/applet/app/src/test/java/com/example/safety/ui/SafetyViewModelsTest.kt:433:51 The corresponding parameter in the supertype 'FoodsRepository' is named 'foodIds'. This may cause problems when calling this function with named arguments.w: file:///app/applet/app/src/test/java/com/example/util/LocaleHelperTest.kt:14:28 'constructor(p0: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/LocaleHelperTest.kt:14:42 'constructor(p0: String!, p1: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/LocaleHelperTest.kt:53:68 'constructor(p0: String!, p1: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/LocaleHelperTest.kt:68:50 'constructor(p0: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/LocaleHelperTest.kt:68:64 'constructor(p0: String!, p1: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/LocaleHelperTest.kt:80:46 'constructor(p0: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/LocaleHelperTest.kt:88:18 'constructor(p0: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/LocaleWrapRobolectricTest.kt:56:28 'constructor(p0: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/NumeralSafetyTest.kt:225:27 'constructor(p0: String!, p1: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/NumeralSafetyTest.kt:257:34 'constructor(p0: String!): Locale' is deprecated. Deprecated in Java.w: file:///app/applet/app/src/test/java/com/example/util/NumeralSafetyTest.kt:257:48 'constructor(p0: String!): Locale' is deprecated. Deprecated in Java.> Task :app:compileDebugUnitTestJavaWithJavac NO-SOURCE> Task :app:processDebugUnitTestJavaRes> Task :app:testDebugUnitTestBUILD SUCCESSFUL in 2m32 actionable tasks: 10 executed, 22 up-to-date
```

### XML Test Results Summary
- `com.example.ui.glass.GlassTierResolverTest`: `14` tests, `0` failures, `0` errors, `0` skipped (timestamp `2026-12-23T19:15:57.026Z`)
- `com.example.muscle3d.ui.ExerciseAnimationTestLogicTest`: `10` tests, `0` failures, `0` errors, `0` skipped (timestamp `2026-12-23T19:15:39.012Z`)
- `com.example.ui.MainBottomBarGlassTierTest`: `7` tests, `0` failures, `0` errors, `0` skipped (timestamp `2026-12-23T19:15:39.998Z`)
- `com.example.ui.ArabicStringsParityTest`: `5` tests, `0` failures, `0` errors, `0` skipped (timestamp `2026-12-23T19:15:39.118Z`)
- Total across targeted suites: `36/36` passed.

## What Was NOT Run
- Did **NOT** run Android Lint (`lint` / `lint_applet`).
- Did **NOT** run any other unit test suites beyond the 4 listed above.
- Did **NOT** run on an emulator or physical phone (no emulator/ADB available here). Runtime rendering, glass backdrop appearance, `TextureView`/`SurfaceView` switching, `.glb` loading, and touch gesture feel on a physical device were NOT verified and are NOT claimed to work on a phone.
