# Known issues (deferred review findings)

Minor findings from the per-task and final reviews of v1 that were deliberately left for later iterations. None blocks use; the ones that did were fixed in the final fix wave.

- **Task 4:** rebased uses t.data!! (implicit)
- **Task 5:** elapsedFromAverage returns Long? never null (plan-mandated); thin tests for clock/factor/countdown boundaries; negative Duration → "0s"
- **Task 6:** secondsToTc ms precision; missing ±12h / tie / nanos / HoldRepeat boundary tests
- **Task 7:** CalibrationSession lastTimed/afterStop track fixes the 50 m gate ignores (start interpolation lost if first post-start fix >50 m); unused lastFix; session test doesn't exercise mid-segment start interpolation; nowMs shadowing
- **Task 9:** fixes from the old provider may still arrive right after toggling "Force Android location manager"; fix age uses the provider's elapsedRealtimeNanos rather than processing time; small disk reads on the main thread at startup
- **Task 10:** rallyNow read in MainScreen body recomposes scaffold each second; 100 ms ModeContent allocations; @Suppress tick trick; hardcoded Color.White in drawer; calibration "tile" is plain text; display cutout insets in landscape; COARSE-only result path opens app settings
- **Task 10:** tickers not lifecycle-aware (keep ticking when stopped); no unit test pinning rally tick phase sign
- **Task 11:** volume keys not intercepted while a ModalBottomSheet is open (volume changes, action not run)
- **Task 12:** allowed ≥24h coerced to 23h in wheel; only Set button clickable (not whole card); sheets skip hide animation
- **Task 13:** elapsed/live distance keep ticking during 3 s stop wait; 200 ms whole-screen recomposition; Settings lacks per-trip unit overrides (they live in Setup sheet — OK); back arrow glyph; action picker saves on toggle
- **Final fix wave:** syncBackgroundService can apply a stale `true` if the setting is switched off in a narrow window (service stays on until next app start/toggle); if startForeground throws, the service stays started but not foreground; +/- HoldButton has no TalkBack onClick action; one IOException on settings read leaves settings at defaults until restart.
