Phase 47A — Body Measurements in CSV Export — Complete (awaiting Arabic)
- [x] Added BODY_MEASUREMENTS dataset type, BodyMeasurementsCsvExporter (UTF-8 BOM, 8 columns, display units)
- [x] Excluded DISMISSED, derived WHR, and weight_entries; header-only on empty range matching existing CSVs
- [x] Added Body measurements card to ExportScreen with 5 English-only export_csv_body_* strings (values-ar/ untouched)
- [x] Added 6 pure-JVM BodyMeasurementsCsvExportTest cases + pendingPhase47AKeys in ArabicStringsParityTest
- Done earlier: Phase 25, Phase 26 (Parts 1–4 + Fix R), Phase 44A–46A
