Phase 46A — Remove Duplicate 3D Session Creation on Tab Entry — Complete
- [x] In FilamentMuscleViewportFactory.Render: remembered SurfaceView(context), passing to AndroidView(factory = { surfaceView })
- [x] Eliminated null -> view MutableState transition that caused duplicate HIT/session_init on warm tab entry
- [x] Preserved all existing SurfaceView configuration, touch listeners, session coordinator, and onTrimMemory releases
- Done earlier: Phase 25 (Body Measurements, Parts 1–5), Phase 44A (Arabic PDF behind switch), Phase 45A (Release hygiene audit)
