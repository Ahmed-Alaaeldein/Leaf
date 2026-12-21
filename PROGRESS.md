Phase 56A: Fix missing `waitForTag` waits in `breakdownSheetShowsFloorAndEstimateNotesOnlyWhenApplicable` (test-only)
- [x] Audited `HydrationUiAndViewModelsTest.kt`: only `breakdownSheetShowsFloorAndEstimateNotesOnlyWhenApplicable` (`:573-582`) lacked `waitForTag` for `diary_hydration_card` / `hydration_log_empty` / `hydration_breakdown_*` (noted `day_report_*` checks at `:808-809` and `:966-967` left untouched per stop rule)
- [x] Confirmed `DiaryScreen.kt:155-156,383-390` + `DiaryViewModel.kt:215-233`: both `hydrationState` and `hydrationEntries` are async `StateFlow`s (`WhileSubscribed(5000)`, initial `Disabled` / Room flow) rendered inside `ModalBottomSheet` (`HydrationDiaryComponents.kt:332-514`)
- [x] Added `waitForTag("diary_hydration_card")` before `:573` and `waitForTag("hydration_log_empty")` after click in `HydrationUiAndViewModelsTest.kt:573-575` (0 production/config/timeout changes)
- [x] Ran `HydrationUiAndViewModelsTest` 5 times consecutively (offline SDK 36): `10/10` passed each run (`0` failed, `0` errors, `0` skipped)
- [x] Full `:app:testDebugUnitTest`: `336` suites, `2117` tests, `2117` passed, `0` failed, `0` errors, `0` skipped; `NO_GIT_REPO`
- Caveat: timing-dependent failure, so these runs show it passes here rather than proving it can never recur
- Done earlier: Phase 55C, 55B, 55A, 55 Step 0, 53F, 54A, 54 Step 0, 53E, 53D, 53C, 53B, 53A, 52B-2, 52B-1, 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
