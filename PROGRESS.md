Phase 50A-FIX1: Stale Test Assertions & Part 3 SDK-36 Offline Diagnostic Report
- [x] `BodyMeasurementBackupAndMigrationTest.kt`: dynamic `resolveCurrentUserDbVersion()` from `UserDatabase.kt` `@Database(version=...)` + `bundled_recipe_log` fix (`2/2` pass)
- [x] `BodyMeasurementAdoptAndExclusionTest.kt`: narrowed `export/` allowlist to 4 Phase 47A files; `diary`/`targets`/`weight` still forbidden (`6/6` pass)
- [x] Part 3 (report only, no edits): ran 5 classes individually & combined under SDK-36 offline + 4 SDK-33 classes natively
- [!] Real failures found (unmodified): `ProgressMuscleTapFeedbackTest` (`2/3`), `BodyMeasurementsLayoutTest` (`3/7` on SDK 33)
- Done earlier: Phase 50A Parts 1–3A, Phase 49C, Phase 48B Parts 1–3, Phase 49A–49B, Phase 48A Parts 1–4
