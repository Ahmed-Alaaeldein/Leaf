Phase 41A — PDF Observations & Recommendations (Part 1 Complete, Awaiting Review for Part 2)
- [x] Updated Step 0 plan with verified wc -l baselines & conditions C1-C14
- [x] PdfObservationModels.kt, PdfFoodSuggestionsRanker.kt, PdfObservationsEngine.kt: pure-Kotlin engine (gaps <70%, >=80% complete, C3 exclusions, UL+folate exempt, allowlist+15%+non-supp UL guard, workout window, tracker 3-err stop+time limit, base target+7d MA weight)
- [x] res/values/strings.xml: full-sentence observation strings & plurals (no forbidden tone words)
- [x] PdfObservationsEngineTest.kt: 25 pure-JVM tests (incl. C4 nutrient-row regression & tone guard)
- [ ] Part 2 (pending review): DAO/repo queries, PdfObservationsGatherer, ExportDataGatherer/PdfReportPaginator/PdfReportWriter/AppContainer wiring, render tests
