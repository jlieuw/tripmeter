# iOS first milestone: Average speed screen

## Intent

Start the native iOS version of SARK Tripmeter (see `CLAUDE.md` › iOS port). Milestone 1 is the
first iOS build that is actually useful in a car: the default **Average speed** screen with live GPS,
behaving exactly as `docs/DESIGN.md` describes for Android. Later milestones add the rest of the app.

Decided by the owner: same repo, shared Kotlin Multiplatform engine, native SwiftUI UI, app in
`ios/`, minimum iOS 17, iPhone and iPad, bundle id `io.github.jlieuw.tripmeter`, paid Apple developer
account available, work on the `kmp-engine` branch.

## Goals

1. **Shared trip/GPS wiring in the engine.** The platform-neutral part of
   `app/.../TripmeterRepository.kt` and `app/.../input/InputActions.kt` moves into
   `engine/src/commonMain` as a `TripmeterCore` (name is the builder's call), with tests in
   `commonTest`. Android is refactored to use it and keeps its behaviour; its unit tests and the
   engine golden tests stay green. This follows the CLAUDE.md rule "move it into the engine first,
   with tests, rather than rewriting it in Swift".
2. **Xcode project** `ios/Tripmeter.xcodeproj` (app target `Tripmeter`, unit test target), building
   the engine through Gradle so a fresh clone builds and runs from Xcode with no manual steps besides
   having JDK 21 and Xcode installed (simulator builds). Device signing: the Apple Team ID lives in an
   untracked `ios/Local.xcconfig` (`DEVELOPMENT_TEAM = ...`), included optionally by a committed
   `ios/Config.xcconfig`; a committed `ios/Local.xcconfig.template` and the README explain the
   one-time step. `ios/Local.xcconfig` and `xcuserdata` go into `.gitignore`. (Owner's choice.)
3. **The Average speed screen on iOS:**
   - Trip 1 and Trip 2 (stacked when tall, side by side when wide), above
     [Gemiddeld (Trip 2) | Snelheid], exactly as DESIGN.md › Screens.
   - Toolbar Reverse · − · Pauze · + acting on both trips (tap ±0.01, hold ±0.1 repeating with
     acceleration, using the engine's `HoldRepeat`).
   - Screen tap resets Trip 1, long-press resets Trip 2 with a short haptic (the Android defaults).
   - GPS status bar (searching, location off, permission denied, precise location needed, poor
     signal, unavailable) with a button that fixes the problem where iOS allows it: request
     permission when not asked yet, otherwise open the app's page in Settings (also for "precise
     location needed", as on Android; no temporary full-accuracy prompt). My call.
   - Trips saved after every operation and every second while running, to `trips.json` in the same
     JSON format as Android (`TripsSnapshot`), written atomically; restored on launch.
   - Screen stays on while the app is visible (`isIdleTimerDisabled`).
   - Dutch texts taken from `app/src/main/res/values/strings.xml` into a String Catalog.
   - Dark theme. (Auto/Licht/Donker choice comes with settings in a later milestone.)
4. **Docs:** README gets an iOS build section; ACCEPTANCE.md gets the items that apply to iOS marked
   (or an iOS column), so the owner can test on an iPhone.

## Non-goals (later milestones)

Background GPS, rally clock in the top bar, Liaison, Kompas, Constructie, the side menu, Settings,
Trips page, calibration, theme choice, analytics, volume-key actions, App Store release. Settings
values the core needs are fixed at the Android defaults: km and km/h, calibration factor 1.0,
standing-still filter on.

## Anti-goals

- iOS showing different numbers than Android for the same GPS input. All distance, speed, trip and
  formatting logic comes from the engine; Swift never reimplements it.
- Android behaviour changing as a side effect of the refactor.
- Golden test values changed to make a test pass.
- Committing generated or private files (built frameworks, `GoogleService-Info.plist`, signing
  material, `xcuserdata`).

## Constraints

- `commonMain` uses no JVM-only APIs (`java.*`, `String.format`, `Math`, `synchronized`,
  `SystemClock`). Time comes in as a parameter (monotonic milliseconds) from the platform.
- Kotlin 2.1.0. The framework is static (`isStatic = true` in `engine/build.gradle.kts`).
- iOS monotonic clock for fix timestamps and readings: `clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW)`
  in ms, taken when the fix is processed. It keeps counting while the device sleeps, like Android's
  `elapsedRealtime()`, so a running trip's elapsed time (and Trip 2's average speed) also grows while
  the phone is locked, as on Android. Not `systemUptime` / `CLOCK_UPTIME_RAW`: those stop during sleep.
  (Builder check finding; the CLAUDE.md mapping table is corrected in the same change.)
- Location: `CLLocationManager`, `desiredAccuracy = kCLLocationAccuracyBestForNavigation`,
  `distanceFilter = kCLDistanceFilterNone`, `activityType = .automotiveNavigation`, When-In-Use
  authorisation only in this milestone. `CLLocation.speed` / `horizontalAccuracy` / `course` /
  `courseAccuracy`: negative means invalid and maps to null.
- Precise location: iOS "reduced accuracy" maps to the existing `LocationStatus.REDUCED`.

## Approaches considered

**Milestone scope.** A) a skeleton app that only proves the engine links; B) the first usable
screen with the wiring moved into the engine. **Owner picked B.**

**Engine into Xcode.**
1. *Gradle build phase* (`./gradlew :engine:embedAndSignAppleFrameworkForXcode` from an Xcode Run
   Script phase): the official KMP path, always up to date, builds only the slice Xcode needs.
   Needs `JAVA_HOME` resolvable from Xcode's environment.
2. *Prebuilt XCFramework* (`assembleTripmeterEngineXCFramework`, referenced from
   `engine/build/XCFrameworks/...`): simple Xcode setup, but stale until rebuilt by hand.
3. *Swift Package binary target*: only pays off when other repos consume the engine.

**Chosen: 1** (my call, owner did not express a preference). The script finds JDK 21 via
`/usr/libexec/java_home -v 21`, falling back to Homebrew's `openjdk@21`. The XCFramework task stays
for CI or distribution.

**Project file.** Hand-made Xcode project using folder-synchronised groups (sources added by putting
files in the folder, so the project file rarely changes) versus a generator (XcodeGen/Tuist, an extra
tool to install). **Chosen: plain Xcode project** (my call), no extra tooling.

**Swift ↔ engine state.** The core exposes state through a small iOS-friendly surface (a listener
callback or a snapshot getter polled by the UI tick) rather than requiring Swift to consume Kotlin
`StateFlow`s directly. SwiftUI holds it in an `@Observable` model. Exact shape is the builder's call;
it must not need a third-party library (no SKIE/KMP-NativeCoroutines in this milestone).

## Shape of the shared core

Moves from `TripmeterRepository` (platform-neutral parts):
- engine + trips state, the pending/bind logic (`initialTrips`, `bindPending`, `PENDING_TIME_MS`),
  `apply(ids, op)` at the current reading and position, `onFix` (heading tracker, odometer, bind on
  first state, standstill detector, `TripOps.onPosition`), `liveSpeedMps`, `anyRunning`,
  `toSnapshot`, settings that feed the engine (calibration factor, stationary filter threshold 1 m/s),
  the "save requested" decision (after every operation, every tick while running), and the location
  status computation (`liveLocationStatus`).
- `plan()` / `TripOpSpec` from `InputActions` (analytics stays on Android), plus `InputAction`
  (currently in `app/.../data/Settings.kt`) and `TripId`.
- `retryDelayMs` may move as a pure helper; the retry loop itself stays per platform.

Stays on each platform: the location source, permission checks, file I/O for `trips.json`
(Android `StateStore`; iOS an equivalent `Data.write(options: .atomic)`), the 1 s ticker, threading
(the core is used from one thread or a platform lock; Kotlin `synchronized` is not available in
common code), background service/policy, analytics.

Existing Android tests that cover moved code (`LiveSpeedTest`, `TripRestoreTest`, `InputActionsTest`,
`RetryDelayTest`) move to `commonTest` so they also run on the iOS simulator.

## iOS app structure (proposal)

```
ios/
  Tripmeter.xcodeproj
  Tripmeter/
    TripmeterApp.swift          app entry, scene phase → visible/not visible
    Core/AppModel.swift         @Observable wrapper around the engine core, 1 s ticker, saving
    Core/LocationService.swift  CLLocationManager → core.onFix
    Core/TripStore.swift        trips.json load/save
    UI/AverageSpeedScreen.swift
    UI/TripPanel.swift, Toolbar.swift, StatusBar.swift, AutoSizeNumber.swift
    Localizable.xcstrings, Assets.xcassets (app icon from docs/play/icon-512.png), Info.plist keys
  TripmeterTests/               XCTest: store round-trip, location mapping (negative → null)
```

## Left to the builder

Exact core API and naming; how Swift observes state; layout breakpoints for "tall vs wide" (match
Android's `OrientationFlex`); number auto-sizing approach; whether hold-repeat timing runs in Swift
with `HoldRepeat` from the engine; test split between XCTest and `commonTest`.

## Done when

The Android SDK (platform 36) is installed on this Mac (owner's choice), so the Android checks run
here after every step of the engine refactor, not only at the end.

- `./gradlew :engine:jvmTest :engine:iosSimulatorArm64Test :app:testDebugUnitTest :app:assembleDebug`
  passes.
- `xcodebuild test` for the iOS scheme passes on an iPhone simulator, and the app builds for iPad.
- On the simulator with a simulated drive (Xcode's "City Run"/"Freeway Drive" location), trips and
  speed move, the toolbar and taps work, and trips survive a relaunch.
- Owner checks on a real iPhone using the ACCEPTANCE.md items marked for iOS.
