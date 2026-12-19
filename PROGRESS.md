Phase 52B-1: Favorite foods — Part 1: storage + repository (no UI)
- [x] Added `FavoriteFoodEntity`, `FavoriteFoodDao`, `FavoritesRepository` (`Default` with `Clock` + `NoOp`) under `com.example.favorites.data`
- [x] `UserDatabase` v7 -> v8 (`AutoMigration(7,8)`, no FK); exported & re-saved `app/schemas/.../UserDatabase/8.json` (`26212` bytes, hash `3470236a7b763c481f518e41d9687f50`); added v8 to `KNOWN_USER_DB_SCHEMA_HASHES` (kept v1–v7)
- [x] Wired `favoritesRepository` in `AppContainer` & `AppViewModelProvider` (`FoodsViewModel`/`FoodDetailViewModel` optional param, no UI); `DefaultCustomFoodsRepository.deleteCustomFood` (also used by `RecipeRepository.deleteRecipe`) prunes favorites
- [x] Backup `tableRowCounts` is dynamic from SQLite (no hard-coded table list in `BackupModels`); fixed stale `schemaVersion == 7` in `BackupRoundTripTest.kt:296`
- [x] Verified: `FavoritesMigrationBackupTest` `7/7`, `BodyMeasurementBackupAndMigrationTest` `2/2`, `BackupZipCodecAndValidationTest` `14/14`, `BackupRoundTripTest` `19/19` (`42/42` pass); `compile_applet` succeeded; no `.git` repo
- Done earlier: Phase 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
