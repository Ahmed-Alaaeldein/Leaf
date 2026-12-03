Phase 23B — Sleep & vitals card on Progress screen (done; 23A complete)
- [x] Unit Prefs & Backup: VitalsTempUnit / VitalsGlucoseUnit + BackupPreferenceRegistry + VitalsSettingsCard controls
- [x] Pure Domain: VitalsPresentation (friendly sources, Sleep bar math, 30d bounds, 3-reading cap, missing/failed separation)
- [x] ViewModel & UI: Separate vitalsState on ProgressViewModel + ProgressVitalsCard at top of ProgressScreen (OFF = uncomposed)
- [x] Accessibility & Neutrality: >=48dp nav/buttons, 320dp/2.0x layout, outlined sleep bar + text stages, non-medical footnote
- [x] Tests: VitalsPresTest, ProgressVitalsVmTest, VitalsUnitSettingsTest (pure-JVM) + compile-only ProgressVitalsUiTest/VitalsSettingsUiTest
