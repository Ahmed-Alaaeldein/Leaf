Phase 52B-2: Favorite foods — Part 2: UI
- [x] Added `ic_star_outline.xml`, 5 English-only strings in `values/strings.xml`, and `pendingPhase52BKeys` in `ArabicStringsParityTest` (no `values-ar/` edits)
- [x] `FoodsViewModel`: `favoriteFoodIds`, `favoriteFoods` (resolved via `getFoodsByIds`, `created_at DESC`, filtered by `matchesSourceFilter`), `favoritesOnly` (in-memory, auto-resets when empty), `toggleFavorite`, `toggleFavoritesOnly`
- [x] `FoodDetailViewModel`: `isFavorite` + `toggleFavorite()`; fixed NPE ordering by declaring `_favoritesOnly` before `FoodsViewModel.init`
- [x] `FoodsScreen`: `FoodsFilterBar` with single `FilterChip` (`foods_favorites_chip`, hidden when no favorites), `favoritesOnly` branch in portrait & landscape, `FavoriteStarIconButton` (`48.dp` target) on `FoodCardItem` & `RecentFrequentFoodCardItem`; `FoodDetailScreen`: `48.dp` star next to food name with badges moved below in `FlowRow`
- [x] Verified: `compile_applet` succeeded; `FavoritesViewModelTest` `6/6`, `FavoritesLayoutTest` `5/5`, `ArabicStringsParityTest` `5/5`, `FoodsRecentFrequentViewModelTest` `4/4` (`20/20` pass); no `.git` repo
- Done earlier: Phase 52B-1, 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
