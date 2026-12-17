Phase 47B — Weight Log CSV Export Complete (English Strings Only)
- [x] `ExportDatasetType.WEIGHT_LOG`, `WEIGHT_LOG_HEADER` (`date,time,weight_kg,weight_lb,source,note`), `WeightLogCsvExporter` (BOM, CRLF, RFC 4180, formula-injection neutralization, exact `0.45359237` lb conversion)
- [x] `ExportDataGatherer`, `ExportViewModel`, `ExportScreen` (`export_weight_log_card`) wired with `WeightEntryRepository.getAllAscSync()`; no DB/DAO/migration/HC/values-ar changes
- [x] 5 `export_csv_weight_*` English strings in `values/strings.xml` + `pendingPhase47BKeys` in `ArabicStringsParityTest`
- [x] `WeightLogCsvExportTest` (7), `WeightLogExportUiAndVmTest` (4), `BodyMeasurementsCsvExportTest` (6), `CsvWriterTest` (3), `ArabicStringsParityTest` (5) pass; `compile_applet` succeeded
- Done earlier: Phase 49A Parts 1–4b, Phase 49B Stage 2, Nutrient Targets layout fix, Phase 48A Parts 1–3
