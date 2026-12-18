Phase 50A Part 1: Liquid Glass Bottom Bar (Settings, Tier Resolver & Tint Tokens)
- [x] Added `liquid_glass_bar_enabled` (false) and `liquid_glass_reduce_on_power_save` (true) to `AppSettings` & `BackupPreferenceRegistry`
- [x] Added `GlassTierResolver.kt` (`GlassTier`, `resolveGlassTier` with thermal >= SEVERE always -> STATIC, `GlassEnvironmentProvider` & Android impl)
- [x] Added `LiquidGlassTint.kt` (named alphas 0.82/0.88/0.78/0.78, Classic Light `onPrimaryContainer`, blended contrast helper)
- [x] Verified Part 1 + existing test suite (`12` test classes pass, `0` fail) & `compile_applet`
- Done earlier: Phase 49C, Phase 48B Parts 1–3, Phase 49A–49B, Phase 48A Parts 1–4
