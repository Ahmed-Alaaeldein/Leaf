Phase 50A Part 3A: Liquid Glass Arabic Placement, Tier Wiring, OFF/STATIC Bar & Diagnostics Override
- [x] Placed `values-ar/liquid_glass_strings.xml` verbatim (`sha256: 26684647...de6cd`, 4 keys) & wired into `ArabicStringsParityTest`
- [x] Added `GlassForceTier` & `applyForcedTier(...)` in `GlassTierResolver.kt`, `liquid_glass_force_tier` (`Excluded`) in `AppSettings`/`BackupModels`
- [x] Wired `AndroidGlassEnvironmentProvider` (ON-only `DisposableEffect` + `ON_RESUME`) & `glassTier` in `MainScreen` -> `MainShell` -> `MainBottomBar`
- [x] Added `glassTier` `OFF` (unchanged) & `STATIC` (`Color.Transparent`, `drawBehind` tint + `1.dp` rim, palette item colors) in `MainBottomBar.kt`
- [x] Added developer `diagnostics_glass_tier_*` selector card (`NONE/STATIC/BLUR/REFRACT`) in `DiagnosticsScreen.kt`
- Done earlier: Phase 50A Parts 1–2, Phase 49C, Phase 48B Parts 1–3, Phase 49A–49B, Phase 48A Parts 1–4
