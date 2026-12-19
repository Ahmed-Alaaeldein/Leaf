Phase 52B: Favorite foods — Step 0 plan only (no code changes)
- [x] Q1–Q5 audited against codebase: no existing favorites feature (`grep` empty)
- [x] Q1: Diary add-food and Foods tab share `FoodsScreen` (`MainScreen.kt:420-422,602-632`); `FoodCardItem`, `RecentFrequentFoodCardItem`, `FoodDetailScreen`, `MyFoodItemCard`, `RecipePickerDialog` are separate
- [x] Q2: Recommend Option A — `favorite_foods(food_id PK, created_at)` in `UserDatabase` v7 -> v8 (`AutoMigration` + `KNOWN_USER_DB_SCHEMA_HASHES`); Option B `STRING_SET` loses order on export (`BackupZipCodec.kt:578`)
- [x] Q3–Q5: Star toggle + collapsible Favorites section/filter plan (2 parts, each `<= 300` lines), English strings + RTL/48dp risks, test plan
- Done earlier: Phase 51C, Phase 52A, Phase 51A, Phase 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, Phase 49C, Phase 48B
