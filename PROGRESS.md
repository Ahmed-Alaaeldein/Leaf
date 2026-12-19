Phase 50A-FIX2: MAX_PATH Renames, Layout Diagnostics & Clipped-Window Test Fixes
- [x] Part 1: renamed 4 long test methods (all Robolectric temp paths < 240 chars); audited 261 other `> 55`-char methods across 53 classes (none renamed)
- [x] Part 2 (`BodyMeasurementsLayoutTest`, SDK 33): b) merged-tree query fixed (`useUnmergedTree = true`), c) & d) `CLIPPED-BY-WINDOW` fixed (`performScrollTo()`) -> `6/7` pass
- [!] Part 2a `REAL DEFECT` (STOP — no prod edit): `body_meas_hc_switch` measures `32.0.dp` tall inside `470dp` window (`BodyMeasurementsSyncCard.kt:123-124,154-155` places `.testTag` after `.minimumInteractiveComponentSize()`)
- [x] Part 3 (`ProgressMuscleTapFeedbackTest`, SDK 36 offline): `CLIPPED-BY-WINDOW` (`t=551..763` > `470dp`) fixed via `performScrollTo()` -> `3/3` pass
- [x] SDK-33 runs: Hydration `4/4`, Nutrition `2/2`, Safety `7/7`, BodyMeasurementsLayout `6/7`; no `.git` repo in workspace
- Done earlier: Phase 50A-FIX1, Phase 50A Parts 1–3A, Phase 49C, Phase 48B Parts 1–3
