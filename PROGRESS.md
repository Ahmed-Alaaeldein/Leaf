Phase 53A: Arabic PDF defaults to ON
- [x] `AppSettings.kt:669`: changed `KEY_ARABIC_PDF_ENABLED` default `false` -> `true` (no migration; saved `false` stays `false`; `BackupModels.kt:120` unchanged)
- [x] `PdfLocaleResolver.kt:17`: updated KDoc to state `(default ON)`; left `AndroidPdfObservationTextResolver.kt:16` untouched (every caller in `AppContainer.kt:256-267` and tests passes `resolvePdfLanguage`)
- [x] `developer_setting_arabic_pdf_desc` checked in `values/strings.xml:1865` and `values-ar/strings.xml:1632` (neither mentions default off; untouched)
- [x] Added `ArabicPdfDefaultTest` (`4/4`); updated 2 default-false assertions in `AppVisualThemeSettingsTest` (`18/18`)
- [x] Verified: `compile_applet` succeeded; 6 test classes `44/44` pass; no `.git` repo
- Done earlier: Phase 52B-2, 52B-1, 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
