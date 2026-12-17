Phase 47B — Weight Log CSV Export Fixed (Empty Time Column)
- [x] `WeightLogCsvExporter.formatRow`: `time` column always `""` (removed `createdAt`-to-time conversion, `TIME_FORMATTER`, `PinnedLocaleFormatters`, `Instant`); header unchanged
- [x] `export_csv_weight_note` updated to `"Exports date, weight in kg and lb, and notes."` (stays in `pendingPhase47BKeys`)
- [x] `WeightLogCsvExportTest` (8), `WeightLogExportUiAndVmTest` (4), `BodyMeasurementsCsvExportTest` (6), `ArabicStringsParityTest` (5) pass; `compile_applet` succeeded
- Done earlier: Phase 49A Parts 1–4b, Phase 49B Stage 2, Nutrient Targets layout fix, Phase 48A Parts 1–3, Phase 47B initial CSV export
