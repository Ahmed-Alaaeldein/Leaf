Phase 19B — Media Audit After GIF->MP4 Switch (done)
- [x] Generic media failure strings + Logcat tag "ExerciseMedia" (key/file/reason, once/visit)
- [x] VideoPlaybackAdapter + VideoMediaDisplay + ExerciseDetailScreen failure isolation
- [x] ThumbnailCache VideoFrameSource + ordered fallback (0 sync -> -1) + failure log
- [x] WorkoutsScreen ExerciseThumbnailView keyed on pack/mediaFolder + exerciseKey
- [x] ExerciseImporter + replaceSourcePack untouched; history FK isolation verified
- [x] Tests: 34 pure-JVM passed; ExMediaPipelineTest & ExerciseMediaLayoutTest compiled
