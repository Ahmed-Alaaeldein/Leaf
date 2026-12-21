Phase 56B: Experimental REFRACT glass tier (Diagnostics-selectable only; default OFF / auto capped at BLUR)
- [x] `GlassTierResolver.kt:33-46`: removed API 33+ `REFRACT` from `resolveGlassTier` (auto max = `BLUR`); kept `applyForcedTier` `sdkCap` allowing `REFRACT` on API 33+ (`:74`)
- [x] `GlassBackdrop.kt:44-130,205-213,256-326`: added `LiquidGlassRefractTokens` (`6.dp` blur, `14.dp` band, `10.dp` strength, `0.12f` delta, `0.87f` floor raised from `0.66f` for WCAG 4.5:1), single-pass `LIQUID_GLASS_REFRACT_AGSL`, cached `RefractEffectCache` (`createChainEffect(blur, shader)`), and `buildBackdropRenderEffect` fallback-to-BLUR seam
- [x] `LiquidGlassTint.kt:32-55`: optional `glassTier` param; `REFRACT` uses `minOf(base, maxOf(floor, base - delta))` (`0.82/0.87/0.78/0.78`); `BLUR`/`STATIC` unchanged
- [x] `MainBottomBar.kt:220-252` + `DiagnosticsScreen.kt:375-382,855` + `strings.xml:1058`: wired `glassTier`, printed `Glass tier:` in clipboard header, labeled chip `REFRACT (experimental)` (EN-only `diagnostics_*` skip list)
- [x] Tests added/updated: `GlassRefractTest` (`4`), `GlassTierResolverTest` (`13`), `LiquidGlassContrastTest` (`3`), `DiagnosticsScreenTest` (`21`), `MainBottomBarGlassTierTest` (`7`), `ArabicStringsParityTest` (`5`)
- [x] Full `:app:testDebugUnitTest` (offline SDK 36): `337` suites, `2126` tests, `2126` passed, `0` failed, `0` errors, `0` skipped (`NO_GIT_REPO`)
- Done earlier: Phase 56B Step 0, 56A, 55C, 55B, 55A, 55 Step 0, 53F, 54A, 54 Step 0, 53E–53A, 52B, 51C–48B
