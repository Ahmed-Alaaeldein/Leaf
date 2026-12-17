Phase 48B Part 1: Hydration Health Connect Data + Coordinator
- [x] `HealthConnectSyncDatabase` v1 -> v2 (`AutoMigration(1, 2)`, `hc_hydration_sync_state`; `2.json` `sha256: c3e151da...`, excluded from `.fitbak`)
- [x] Mirrored hydration sync domain/data under `healthconnect/hydration/` (`fit_water_<id>`, `Volume.milliliters`, 500 ms `observeFromDate` debounce)
- [x] Added `WRITE_HYDRATION` permission, `hc_hydration_write_enabled`/`hc_hydration_last_write_ms` settings, gateway, DI, app startup & `onResume`
- [x] Tests pass: mapper 5/5, reconciler 4/4, coordinator 8/8, Robolectric DB/backup 4/4, manifest 2/2, nutrition sync 37/37, parity 5/5; `compile_applet` ok
- Done earlier: Phase 49A–49B, Phase 48A Parts 1–4, Phase 47A–47B CSV exports & Arabic placement
