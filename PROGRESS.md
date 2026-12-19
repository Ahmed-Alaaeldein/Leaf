Phase 50A-3B-1: Option B Backdrop + BLUR Tier (No AGSL, No Option C)
- [x] `GlassBackdropGeometry.kt` (58 lines) + `GlassBackdropGeometryTest.kt` (`10/10` pass): pure vertical-mirror mapping & zero/neg/NaN guards
- [x] `GlassBackdrop.kt` (194 lines): `GlassBackdropState`, Rule-C2 `glassSource` (no effect on full-screen layer), bar-sized `glassBackdropEffect` (`BlurEffect` 20.dp `@RequiresApi(31)`, `TileMode.Clamp`), once-per-process `Log.w` + session fallback to STATIC
- [x] `MainScreen.kt` (+19 lines) & `MainBottomBar.kt` (+19 lines): wired ONLY when `tier >= BLUR` & bar visible; `OFF`/`STATIC` create no layer, wrapper Box, or tags; `REFRACT` renders as `BLUR`
- [x] Verified: `compile_applet` succeeded; 6 test classes `43/43` pass (Robolectric does not render `RenderEffect` pixels)
- [x] Total production diff: `294` lines (`<= 300`); no `.git` repo in workspace
- Done earlier: Phase 50A-FIX3, FIX2, FIX1, Parts 1–3A, Phase 49C, Phase 48B Parts 1–3
