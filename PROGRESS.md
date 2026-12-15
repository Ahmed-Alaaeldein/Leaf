Phase 48A — Hydration (Water Log) — Part 1 Complete (no UI / no target logic)
- [x] WaterLogEntity (water_log + index on date, logged_at), WaterLogDao, Default/NoOpWaterLogRepository wired in AppContainer
- [x] UserDatabase v6 -> v7 AutoMigration + 7.json schema (61ca1236925257a9653c1008d0669c62); 10 existing tables byte-identical
- [x] 5 hydration AppSettings keys (defaults, clamping, default methods) registered as Included in BackupPreferenceRegistry
- [x] Pure-JVM (8) + Robolectric (3+1+1) tests passing across schema/registry, validation, v6->v7 migration, v6 restore, and round-trip
- Done earlier: Phase 25, Phase 26 (Parts 1–4 + Fix R), Phase 44A–47A
