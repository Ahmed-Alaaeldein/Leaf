Phase 53F: Per-export PDF language choice with two buttons (EN & AR), replacing Developer Options switch
- [x] `ExportModels.kt` + `ExportDataGatherer.kt` + `AppContainer.kt`: `PendingExportRequest.pdfLanguage: PdfLanguage?`, explicit AR/EN providers (`null` preserves prior path), keeping existing English font fallback
- [x] `ExportViewModel.kt` + `ExportScreen.kt`: `prepareExport(datasetType, pdfLanguage)`, removed `showPdfEnglishOnlyNote`, stacked `export_pdf_en_button` and `export_pdf_ar_button` (`MinTouchTarget`)
- [x] `SettingsScreen.kt` + `AppSettings.kt` + `values*/strings.xml`: removed `settings_row_arabic_pdf` UI & `export_pdf_english_only_note`; deprecated `arabicPdfEnabled` kept for backup restore
- [x] Updated/added tests (`PdfLanguageChoiceTest`, `ExportViewModelTest`, `ExportScreenLayoutTest`, `ArabicPdfLocaleAndStringsTest`, `ArabicStringsParityTest`)
- [x] Verified: `compile_applet` succeeded; full `:app:testDebugUnitTest` (offline SDK 36) `335` suites, `2111` tests, `2111` passed, `0` failed, `0` errors, `0` skipped; `NO_GIT_REPO`
- Done earlier: Phase 54A, 54 Step 0, 53E, 53D, 53C, 53B, 53A, 52B-2, 52B-1, 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
