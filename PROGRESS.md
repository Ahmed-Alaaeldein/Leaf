Phase 37 — Supplement logging fixes
- [x] C1/C3/C4: nutrients.json updated (82 hasData=true + 16 hasData=false = 98), 8 B-vitamins renamed, inositol_mg & paba_mg added to catalog & noReferenceValue
- [x] C2: FoodsRepository skip-import syncs nutrients table from nutrients.json via shared parseAndValidateNutrients/syncNutrientsCatalog
- [x] C5: FoodDetailViewModel defaults new supplement logs to 1 serving / 1; FoodDetailScreen hides calculated_grams_text for supplements
- [x] C6: DayNutrientAggregator.formatBreakdownPortion shared by DiaryScreen & DayReportScreen (no (X g) for supplements, plurals from strings.xml)
- [x] C7/C8/C9: CustomFoodScreen supplement helpers for choline_mg & folate_ug; verified end-to-end 98-nutrient flows
- [x] C10/C12: Added pure-JVM SupplementLoggingVmTest; updated 96->98 counts & CHANGELOG.md
