Phase 26 — Write Food Diary Nutrition to Health Connect (Part 2) — Complete (awaiting Part 3 UI)
- [x] Added WRITE_NUTRITION permission + hc_nutrition_write_enabled & hc_nutrition_last_write_ms settings
- [x] Implemented HealthConnectGateway / RealHealthConnectGateway batch write & delete (100/batch, manualEntry)
- [x] Implemented NutritionSyncCoordinator (Mutex + coalescing, debounced diary observer, removeAll, Status flow)
- [x] Wired foreground triggers (App start/resume + Room diary observer) & verified 29 nutrition tests + manifest/backup
- Done earlier: Phase 25 (Body Measurements), Phase 26 Part 1 (Mapping/Hash/Sync DB), Phase 44A–46A
