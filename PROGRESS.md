Phase 23A — Vitals and sleep from Health Connect (data, permissions, Settings)
- [x] Manifest + Backup: 9 READ_* Health Connect permissions + vitals_data_enabled pref + rationale copy
- [x] Pure Domain: VitalsDomain (single-origin per metric, 5000/20 caps, canonical helpers, sleep/DST rules)
- [x] Data Layer: HealthDayCacheSupport shared helper + RealHealthConnectGateway + DefaultVitalsRepository
- [x] Settings UI: VitalsSettingsCard + SettingsViewModel denial/grant/open-HC flow + AppContainer/Provider
- [x] Tests: HealthDayWindowTest, VitalsDomainTest, VitalsRepositoryTest, SettingsVitalsVmTest + compile-only UI test
