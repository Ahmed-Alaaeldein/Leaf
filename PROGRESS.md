Phase 50A-FIX3: `body_meas_hc_switch` 48dp Tap Target Proof (No Production Changes)
- [x] Part 1 proof test `` `hc switch tap target is 48dp` `` (`Density(1f, 2f)`, RTL, Classic Dark `320dp`): bounds `52.0 × 32.0 dp` (`left=252, top=106, right=304, bottom=138`)
- [x] Tap results: `a_left_7dp (245,122)=false` (7dp outside 52dp-wide switch = 33dp from center), `b_top_7dp (278,99)=true`, `c_bottom_7dp (278,145)=true`
- [x] Part 2 (real target is `52 × 48 dp` via `minimumInteractiveComponentSize()`): no production edit; replaced switch 48dp assert with comment referencing tap proof test; kept all other 48dp asserts
- [x] Part 3 (SDK 33, no SDK 36 override): `BodyMeasurementsLayoutTest` `8/8` pass; `com.example.bodymeasurements.*` `39/39` pass (7 classes, 0 fail, 0 skip)
- [x] No `.git` repo in workspace
- Done earlier: Phase 50A-FIX2, Phase 50A-FIX1, Phase 50A Parts 1–3A, Phase 49C, Phase 48B Parts 1–3
