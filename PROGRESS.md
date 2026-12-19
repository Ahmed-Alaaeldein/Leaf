Phase 53D: Make whole test suite one Robolectric SDK (36)
- [x] Tests & test resources only (0 production lines); left `app/build.gradle.kts` (`forkEvery = 200`, `targetSdk = 36`) untouched
- [x] Inventory: `163` Robolectric classes (`55` `sdk=[33]`, `100` class `sdk=[36]`, `3` class+method `sdk=[36]`, `5` no-`@Config` sdk) + `172` non-Robolectric JVM classes (`335` files total); no custom runners or `@Config(shadows=...)`; 40 files use `application = Application::class`, rest use `WorkoutFitnessApplication` (`WorkoutFitnessApplication.kt:19-77`, no SDK checks)
- [x] Switched all 55 `sdk = [33]` files to `sdk = [36]` (0 `sdk=[33]` left); created `app/src/test/resources/robolectric.properties` (`sdk=36`)
- [x] Shared-JVM 15-class run (`JAVA_TOOL_OPTIONS` offline SDK 36): `80/80` passed (`LocaleWrapRobolectricTest` `1/1`, `DiagnosticsScreenTest` `18/18`, zero `FileSystemAlreadyExistsException`/`UnsatisfiedLinkError`)
- [x] Full `:app:testDebugUnitTest` run: `2101` total (`2101` passed, `0` failed, `0` errors, `0` skipped across `333` test XML suites in `2m 59s`); no `.git` repo
- Done earlier: Phase 53C, 53B, 53A, 52B-2, 52B-1, 52B Step 0, 51C, 52A, 51A, 51B, 50A-3B-1, FIX3, FIX2, FIX1, Parts 1–3A, 49C, 48B
