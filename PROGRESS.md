Phase 42B — Independent Muscle Map Look Switch (Original / Studio)
- [x] AppSettings & Backup: MuscleMapLook (ORIGINAL default, key "muscle_map_look"), BackupPreferenceRegistry Included STRING
- [x] Theme & Activities: LocalMuscleMapLook + isStudio in EditorialTokens/Theme; wired in MainActivity & PermissionsRationaleActivity
- [x] Muscle-map wiring: ProgressVolumeComponents (5), WorkoutsScreen (3), BodyMapFigure, ExerciseMusclesFigure, Muscle3dLabScreen
- [x] Settings & 3D runtime: Segmented Original/Studio + helper in Settings Appearance; LaunchedEffect + SessionResetter fix
- [x] Pure-JVM tests: AppVisualThemeSettingsTest (+5), AppVisualThemeBackupTest (+2), ThemeTokensTest (+1), MuscleMapLookPaletteTest (5), Editorial3dSessionResetTest (+1)
