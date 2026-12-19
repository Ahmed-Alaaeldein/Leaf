Phase 53C: Fix stale user-DB version assertion and long test names
- [x] Tests only (0 production lines changed)
- [x] `HydrationBackupAndMigrationTest.kt:106`: replaced hard-coded `7` with `readLatestSchemaFixture("com.example.diary.data.UserDatabase").first` (kept source archive `assertEquals(6, summary.userDbVersion)` at `:153`)
- [x] Part 2 sweep: classified all `PRAGMA user_version` / `userDbVersion` / `schemaVersion` / `UserDatabase` assertions; only `HydrationBackupAndMigrationTest:106` was stale
- [x] Part 3 sweep: renamed 30 test methods `>40` chars across all 15 Robolectric disk/DB/backup test files to `<=40` chars (mechanical renames only); reported 30 classes `>30` chars and 286 in-memory + 868 JVM/UI methods untouched
- [x] Verified standalone: 16/16 classes passed (`74/74`, `0` failures/errors/skipped); no `.git` repo
- Done earlier: Phase 53B, 53A, 52B-2, 52B-1, 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
