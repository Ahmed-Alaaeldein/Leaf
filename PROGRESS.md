Phase 50A Part 2: Liquid Glass Settings UI (English Strings, ViewModel, Appearance Rows)
- [x] Added 4 English keys (`liquid_glass_*`) to `values/strings.xml` and `pendingPhase50AKeys` to `ArabicStringsParityTest.kt`
- [x] Exposed `liquidGlassBarEnabled` / `liquidGlassReduceOnPowerSave` flows & setters in `SettingsViewModel.kt`
- [x] Created `LiquidGlassSettingsRows.kt` (`48dp` targets, disabled secondary row when OFF, RTL/1.3x safe) in `SettingsScreen` Appearance card
- [x] Added `SettingsLiquidGlassVmTest` & `LiquidGlassSettingsRowsTest` (SDK 33); all 28 test classes pass & `compile_applet` green
- Done earlier: Phase 50A Part 1, Phase 49C, Phase 48B Parts 1–3, Phase 49A–49B, Phase 48A Parts 1–4
