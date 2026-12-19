Phase 53B: Heart for favorites, play icon for "Start a routine"
- [x] Added `ic_favorite.xml`, `ic_favorite_border.xml`, `ic_play_arrow.xml` (`24dp`, viewport `24`, `#FFFFFFFF`)
- [x] Swapped favorites icons in `FoodsScreen.kt` (`323`, `640`, `891`, `1192`) and `FoodDetailScreen.kt` (`215`); kept tint rules, `48.dp` target, and test tags unchanged
- [x] Swapped `QuickAddSheet.kt:236` (`START_ROUTINE`) to `ic_play_arrow`; kept `DayReportScreen.kt:524` (`ic_star`) untouched
- [x] Deleted `ic_star_outline.xml` after grep showed 0 references; kept `ic_star.xml`
- [x] Updated `values/strings.xml:2214` `foods_favorites_empty_subtitle` to `"Tap the heart on any food to save it here."` (`values-ar/` untouched)
- [x] Verified: `compile_applet` succeeded; 6 test classes `34/34` pass (`LandscapeFoodsAndDialogsTest` `2/2` & `QuickAddAndBottomNavTest` `8/8` standalone); no `.git` repo
- Done earlier: Phase 53A, 52B-2, 52B-1, 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
