# iOS First Milestone Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A native SwiftUI iPhone/iPad app showing the Average speed screen with live GPS, built on the shared Kotlin engine, after moving the platform-neutral trip/GPS wiring from the Android app into the engine.

**Architecture:** A new single-threaded `TripmeterCore` in `engine/src/commonMain` owns the odometer, trips, heading tracker, standstill detector and the "what to save" decisions; Android's `TripmeterRepository` and the iOS `AppModel` each wrap it with their own location source, clock, threading and file I/O. The Xcode project in `ios/` builds the engine via Gradle's `embedAndSignAppleFrameworkForXcode` in a Run Script phase.

**Tech Stack:** Kotlin 2.1.0 Multiplatform (JVM + iosArm64/iosSimulatorArm64, static framework `TripmeterEngine`), kotlinx-serialization, kotlin.test; Android Gradle/Compose; Xcode 27.3, Swift, SwiftUI (iOS 17, `@Observable`), CoreLocation, XCTest.

**Spec:** `docs/superpowers/specs/2026-12-19-ios-first-milestone-design.md` (read it with this plan). Repo rules: `CLAUDE.md`.

## Global Constraints

- Branch `kmp-engine`. Conventional commits authored by the owner; no `Co-Authored-By` or AI attribution lines.
- `JAVA_HOME=/opt/homebrew/opt/openjdk@21` for every Gradle command on this Mac.
- `commonMain`: no `java.*`, `String.format`, `Math`, `synchronized`, `SystemClock`. Time is passed in as monotonic ms (`nowMs: Long`).
- Never change golden test values (`engine/src/jvmTest/resources/golden`).
- Android behaviour must not change; Android defaults used on iOS: km, km/h, no extra speed decimal, calibration factor 1.0, standing-still filter on (threshold 1.0 m/s), tap = `RESET_TRIP1`, long-press = `RESET_TRIP2`.
- iOS: deployment target 17.0, `TARGETED_DEVICE_FAMILY = 1,2`, bundle id `io.github.jlieuw.tripmeter`, display name `SARK Tripmeter`.
- iOS clock: `clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW) / 1_000_000` (keeps counting during sleep). Never `systemUptime` / `CLOCK_UPTIME_RAW`.
- iOS location: `kCLLocationAccuracyBestForNavigation`, `kCLDistanceFilterNone`, `.automotiveNavigation`, When-In-Use only; negative `speed`/`horizontalAccuracy`/`course`/`courseAccuracy` → `nil`.
- Never commit: `ios/Local.xcconfig`, `xcuserdata/`, built frameworks, `GoogleService-Info.plist`, `local.properties`, signing material.
- Dutch UI texts: copy values verbatim from `app/src/main/res/values/strings.xml`, using the Android resource names as String Catalog keys (source language `nl`).

## Review Focus

1. **Missing or corrupt `trips.json` on iOS** → app starts with two fresh running trips, never crashes (Task 5 test `testCorruptFileLoadsNil`).
2. **Phone locked / app in background mid-trip** → location updates stop (no background mode), elapsed time keeps counting with the sleep-inclusive clock, and trips resume on return without phantom distance (Task 5 test `testClockIsMonotonicMs`; Task 7 ACCEPTANCE item).
3. **Permission changed in Settings while the app is away** (denied, reduced accuracy, Location Services off) → status bar shows the right message on return and the button leads somewhere useful (Task 5 test `testPermissionMapping`).
4. **Invalid CoreLocation values** (negative speed, accuracy, course) → mapped to `nil`, never fed to the engine as negatives (Task 5 test `testNegativeValuesBecomeNil`).
5. **Hold-repeat interrupted** (finger slides off the button, app goes to background) → repeating stops; a tap never also fires a hold step (Task 6, manual check + ACCEPTANCE item).

---

### Task 1: Android SDK on this Mac, green baseline

**Files:**
- Create (untracked): `local.properties`

- [ ] **Step 1: Install the SDK**

Run: `brew install --cask android-commandlinetools` then
`yes | sdkmanager --sdk_root="$HOME/Library/Android/sdk" "platform-tools" "platforms;android-36" "build-tools;36.0.0"` and `yes | sdkmanager --sdk_root="$HOME/Library/Android/sdk" --licenses`.
If the cask asks for sudo (no terminal here), stop and ask the owner to run it in Terminal.

- [ ] **Step 2: Point the build at it**

Write `local.properties` with `sdk.dir=/Users/jlieuw/Library/Android/sdk` (already in `.gitignore`).

- [ ] **Step 3: Baseline**

Run: `./gradlew :engine:jvmTest :engine:iosSimulatorArm64Test :app:testDebugUnitTest :app:assembleDebug`
Expected: BUILD SUCCESSFUL. Record the test counts (engine jvm 168, ios 161, plus the app count) for later comparison. No commit (nothing tracked changed).

---

### Task 2: Input actions and trip ids in the engine

**Files:**
- Create: `engine/src/commonMain/kotlin/io/github/jlieuw/tripmeter/engine/InputActions.kt`
- Create: `engine/src/commonTest/kotlin/io/github/jlieuw/tripmeter/engine/InputActionsTest.kt` (moved from `app/src/test/.../input/InputActionsTest.kt`, which is deleted)
- Modify: `app/src/main/kotlin/io/github/jlieuw/tripmeter/app/input/InputActions.kt`, `app/.../TripmeterRepository.kt` (remove `enum class TripId`), `app/.../data/Settings.kt` (remove `enum class InputAction`)

**Interfaces:**
- Produces (package `io.github.jlieuw.tripmeter.engine`):
  - `enum class TripId { TRIP1, TRIP2 }`
  - `enum class InputAction { RESET_TRIP1, RESET_TRIP2, PLUS_10, PLUS_100, MINUS_10, MINUS_100, PAUSE_TRIPS }` (same order; Android stores names in DataStore)
  - `sealed interface TripOpSpec { data object Reset; data class Add(val meters: Double); data object TogglePause }`
  - `fun plan(actions: Set<InputAction>, trip1Unit: DistanceUnit, trip2Unit: DistanceUnit): List<Pair<Set<TripId>, TripOpSpec>>` (same grouping as today's `plan`)
  - `fun TripOpSpec.applyTo(t: Trip, r: OdoReading, geo: GeoPoint?): Trip` (Reset → `TripOps.reset`, Add → `TripOps.add`, TogglePause → `TripOps.setPaused(t, r, !t.config.paused, geo)`)
- Android keeps its imports working with `typealias TripId = io.github.jlieuw.tripmeter.engine.TripId` in `app/.../TripmeterRepository.kt` and `typealias InputAction = io.github.jlieuw.tripmeter.engine.InputAction` in `app/.../data/Settings.kt`, plus `fun plan(actions, s: Settings) = plan(actions, s.effectiveTrip1Unit, s.effectiveTrip2Unit)` in the app's `InputActions.kt`. Analytics stays in the app.

- [ ] **Step 1: Move the test** to `commonTest` using `kotlin.test.assertEquals` and the new signature, same five cases and values, e.g.
  `assertEquals(TripOpSpec.Add(-160.9344), plan(setOf(InputAction.MINUS_100), DistanceUnit.MI, DistanceUnit.MI).single().second)` and
  `assertEquals(listOf(setOf(TripId.TRIP1) to TripOpSpec.Add(10.0), setOf(TripId.TRIP2) to TripOpSpec.Add(16.09344)), plan(setOf(InputAction.PLUS_10), DistanceUnit.KM, DistanceUnit.MI))`.
  Add `applyTo_togglePause_flips_each_trip`: a paused trip becomes unpaused and an unpaused one paused.
- [ ] **Step 2:** Run `./gradlew :engine:jvmTest --tests '*InputActionsTest*'` → FAIL (unresolved `plan`).
- [ ] **Step 3:** Implement the engine file; switch the app to the typealiases and delegating `plan`; `InputActions.execute` uses `spec.applyTo`.
- [ ] **Step 4:** Run `./gradlew :engine:jvmTest :engine:iosSimulatorArm64Test :app:testDebugUnitTest :app:assembleDebug` → BUILD SUCCESSFUL, counts as baseline (engine +6 per target incl. the new test, app −5).
- [ ] **Step 5:** Commit `refactor: input actions and trip ids move to the engine`.

---

### Task 3: TripmeterCore and trips JSON in the engine; Android uses them

**Files:**
- Create: `engine/src/commonMain/kotlin/io/github/jlieuw/tripmeter/engine/TripmeterCore.kt`
- Create: `engine/src/commonMain/kotlin/io/github/jlieuw/tripmeter/engine/TripsJson.kt`
- Create: `engine/src/commonTest/kotlin/io/github/jlieuw/tripmeter/engine/TripmeterCoreTest.kt`, `LiveSpeedTest.kt`, `RetryDelayTest.kt`, `TripsJsonTest.kt`
- Modify: `app/.../TripmeterRepository.kt`, `app/.../data/StateStore.kt`, `app/.../ui/controls/TripToolbar.kt`
- Modify: `app/src/test/.../TripRestoreTest.kt` (keep only the `permissionStatus` cases; trip cases move to `TripmeterCoreTest`); delete `app/src/test/.../LiveSpeedTest.kt`, `RetryDelayTest.kt` (moved)

**Interfaces:**
- Consumes: Task 2's `TripId`, `InputAction`, `plan`, `applyTo`.
- Produces (package `io.github.jlieuw.tripmeter.engine`):
  - Moved unchanged (now public): `PENDING_TIME_MS`, `PENDING_READING`, `initialTrips(snapshot: TripsSnapshot?): Map<TripId, Trip>`, `bindPending(t: Trip, r: OdoReading): Trip`, `Trip.isRunning(): Boolean`, `SPEED_STALE_MS = 3000L`, `liveSpeedMps(state: OdoFix?, nowMs: Long): Double`, `retryDelayMs(attempt: Long): Long`, `Map<TripId, Trip>.anyRunning()`, `Map<TripId, Trip>.toSnapshot(r: OdoReading)`, `const val STATIONARY_BELOW_MPS = 1.0`.
  - `object TripsJson { fun encode(s: TripsSnapshot): String; fun decode(text: String): TripsSnapshot? }` — `Json { ignoreUnknownKeys = true }`, decode returns null on any exception. Android `StateStore` uses it (byte-identical output to today).
  - `class TripmeterCore(saved: TripsSnapshot?, nowMs: Long)` — not thread-safe; callers confine it to one thread or a lock:
    - `val trips: Map<TripId, Trip>`; `val heading: Double?`; `val lastFix: Fix?`; `val lastFixMs: Long?`
    - `fun setCalibrationFactor(f: Double)`; `fun setStationaryFilter(on: Boolean)` (null threshold when off); `fun resetLocation()`
    - `fun onFix(fix: Fix, bearingDeg: Double?, bearingAccuracyDeg: Double?, nowMs: Long): Double?` — does exactly what `TripmeterRepository.onLocation` does inside the lock today (heading tracker, `engine.onFix`, bind pending on the first state, standstill, `TripOps.onPosition`); returns the course sample (bearing) when the heading tracker accepted it, else null.
    - `fun reading(nowMs: Long): OdoReading`; `fun speedMps(nowMs: Long): Double`
    - `fun apply(ids: Set<TripId>, nowMs: Long, op: (Trip, OdoReading, GeoPoint?) -> Trip): TripsSnapshot` — returns the snapshot to save.
    - `fun execute(actions: Set<InputAction>, trip1Unit: DistanceUnit, trip2Unit: DistanceUnit, nowMs: Long): TripsSnapshot`
    - `fun toggleReversed(nowMs: Long): TripsSnapshot` and `fun togglePaused(nowMs: Long): TripsSnapshot` — both trips take `!trip1.flag` (Trip 1 leads, as in `TripToolbar`).
    - `fun tick(nowMs: Long): TripsSnapshot?` — snapshot when any trip is running, else null.
    - `fun resetStandstill(nowMs: Long)`; `fun stillForMs(nowMs: Long): Long`
    - `fun locationStatus(permission: LocationStatus?, nowMs: Long): LocationStatus` — `liveLocationStatus(permission, lastFix?.accuracyM, lastFix?.speedMps, lastFixMs?.let { nowMs - it })`. Used by iOS; Android keeps its own `recomputeStatus` (uses the Location's own timestamp) so its behaviour is unchanged.
- Android `TripmeterRepository` keeps its `lock`, flows, location/permission/service code; replaces `engine`, `bound`, `headingTracker`, `standstill` and the trip mutation with calls into one `TripmeterCore`, publishing `core.trips` to `_trips` after each mutation and handing returned snapshots to `pendingSave`. `TripToolbar` uses `repo.apply` via new `repo.toggleReversed()` / `repo.togglePaused()` that call the core.

- [ ] **Step 1: Write the failing tests** (kotlin.test):
  - `LiveSpeedTest`, `RetryDelayTest`: moved verbatim (assertions unchanged).
  - `TripmeterCoreTest`: the trip cases from `TripRestoreTest` rewritten against the core (restored trips frozen before the first fix with saved distance 1234.0 / elapsed 60_000; bound at the first engine state; a pending trip shown before binding); plus
    `fix_moves_both_trips` (two fixes 100 m apart, accuracy 5, speed 10 → both trips > 0 and equal),
    `toggleReversed_trip1_leads` (trip2 reversed, trip1 not → both reversed after),
    `tick_returns_snapshot_only_while_running` (both paused → null),
    `stationary_filter_off_counts_slow_wander` (setStationaryFilter(false), fixes 30 m apart at speed 0.5 → distance > 0; on → 0).
  - `TripsJsonTest`: round-trip equals; `decode("{not json")` is null; `decode` ignores an unknown key.
- [ ] **Step 2:** `./gradlew :engine:jvmTest` → FAIL (unresolved references).
- [ ] **Step 3:** Implement `TripsJson` and `TripmeterCore` by moving the logic out of `TripmeterRepository` (no new behaviour); make the Android changes above.
- [ ] **Step 4:** `./gradlew :engine:compileCommonMainKotlinMetadata :engine:jvmTest :engine:iosSimulatorArm64Test :app:testDebugUnitTest :app:assembleDebug` → BUILD SUCCESSFUL; golden tests untouched.
- [ ] **Step 5:** Commit `refactor: trip and GPS wiring moves to the engine as TripmeterCore`.

---

### Task 4: Xcode project that builds the engine

**Files:**
- Create: `ios/Tripmeter.xcodeproj/project.pbxproj` (+ `project.xcworkspace/contents.xcworkspacedata`, shared scheme `xcshareddata/xcschemes/Tripmeter.xcscheme` with the test target)
- Create: `ios/Config.xcconfig`, `ios/Local.xcconfig.template`
- Create: `ios/Tripmeter/TripmeterApp.swift` (placeholder view showing `Format.shared.trip(m: 1234.0, u: .km)`), `ios/Tripmeter/Assets.xcassets` (AppIcon 1024 from `docs/play/icon-512.png` upscaled with `sips -z 1024 1024`, AccentColor)
- Create: `ios/TripmeterTests/EngineLinkTests.swift`
- Modify: `.gitignore`, `README.md` (iOS build section), `CLAUDE.md` (clock row of the mapping table)

**Interfaces:**
- Produces: target `Tripmeter` (app) and `TripmeterTests` (unit tests, host app), scheme `Tripmeter`, folders `ios/Tripmeter/` and `ios/TripmeterTests/` as file-system-synchronized groups (objectVersion 77), so later tasks add Swift files just by creating them.

Project settings (both configurations unless noted):
- `IPHONEOS_DEPLOYMENT_TARGET = 17.0`, `TARGETED_DEVICE_FAMILY = "1,2"`, `PRODUCT_BUNDLE_IDENTIFIER = io.github.jlieuw.tripmeter` (tests: `.tests`), `INFOPLIST_KEY_CFBundleDisplayName = "SARK Tripmeter"`, `GENERATE_INFOPLIST_FILE = YES`, `SWIFT_VERSION = 6.0`, `CODE_SIGN_STYLE = Automatic`, `ENABLE_USER_SCRIPT_SANDBOXING = NO`
- `INFOPLIST_KEY_NSLocationWhenInUseUsageDescription = "SARK Tripmeter gebruikt je locatie om afstand en snelheid te meten."`, `INFOPLIST_KEY_UIUserInterfaceStyle = Dark`, `INFOPLIST_KEY_UILaunchScreen_Generation = YES`, all four orientations on iPhone and iPad
- `FRAMEWORK_SEARCH_PATHS = $(SRCROOT)/../engine/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)`, `OTHER_LDFLAGS = $(inherited) -framework TripmeterEngine`
- Run Script phase "Build engine", before Compile Sources, in the app target:

```sh
if [ -z "$JAVA_HOME" ]; then
  JAVA_HOME=$(/usr/libexec/java_home -v 21 2>/dev/null || echo /opt/homebrew/opt/openjdk@21)
fi
export JAVA_HOME
cd "$SRCROOT/.."
./gradlew :engine:embedAndSignAppleFrameworkForXcode
```
- `ios/Config.xcconfig` is the base configuration of both targets and contains `#include? "Local.xcconfig"`; the template holds `DEVELOPMENT_TEAM = YOUR_TEAM_ID`.
- `.gitignore` adds `ios/Local.xcconfig`, `xcuserdata/`, `ios/build/`, `GoogleService-Info.plist`.
- `CLAUDE.md` clock row becomes: `clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW)` (keeps counting during sleep, like elapsedRealtime), taken when the fix is processed.

- [ ] **Step 1: Write the failing test** `EngineLinkTests.testFormatTripComesFromEngine`: `XCTAssertEqual(Format.shared.trip(m: 1234.0, u: .km), "1.23")`. (Check the expected string against `FormatTest` first; use whatever `Format.trip(1234.0, KM)` returns there.)
- [ ] **Step 2:** Create the project files, then run
  `xcodebuild test -project ios/Tripmeter.xcodeproj -scheme Tripmeter -destination 'platform=iOS Simulator,name=iPhone 18 Pro'` → before the script phase exists it fails with "No such module 'TripmeterEngine'"; after, PASS.
- [ ] **Step 3:** `xcodebuild build -project ios/Tripmeter.xcodeproj -scheme Tripmeter -destination 'generic/platform=iOS Simulator'` and the same with an iPad simulator name from `xcrun simctl list devices available` → BUILD SUCCEEDED.
- [ ] **Step 4:** README iOS section: requirements (Xcode, JDK 21), open `ios/Tripmeter.xcodeproj`, device builds need `cp ios/Local.xcconfig.template ios/Local.xcconfig` with your Team ID, the `xcodebuild test` command.
- [ ] **Step 5:** `git status` shows no `xcuserdata` or `Local.xcconfig`; commit `build(ios): Xcode project building the shared engine`.

---

### Task 5: iOS core: clock, trip store, location, app model

**Files:**
- Create: `ios/Tripmeter/Core/Clock.swift`, `Core/TripStore.swift`, `Core/LocationService.swift`, `Core/LocationMapping.swift`, `Core/AppModel.swift`
- Create: `ios/TripmeterTests/ClockTests.swift`, `TripStoreTests.swift`, `LocationMappingTests.swift`

**Interfaces:**
- Consumes: Task 3 `TripmeterCore`, `TripsJson`, `LocationStatus`; Task 2 `InputAction`, `TripId`.
- Produces:
  - `enum Clock { static func nowMs() -> Int64 }` (CLOCK_MONOTONIC_RAW, ms)
  - `struct TripStore { init(url: URL); func load() -> TripsSnapshot?; func save(_ s: TripsSnapshot) throws }` — `TripsJson.encode/decode`, `Data.write(to:options: .atomic)`; default URL `Application Support/trips.json` (create the directory).
  - `func makeFix(_ loc: CLLocation) -> (fix: Fix, bearing: Double?, bearingAccuracy: Double?)` — negative speed/accuracy/course/courseAccuracy → nil.
  - `func permissionStatus(servicesEnabled: Bool, authorization: CLAuthorizationStatus, accuracy: CLAccuracyAuthorization) -> LocationStatus?` — services off → `.disabled`; `.notDetermined` → `.notAsked`; `.denied`/`.restricted` → `.denied`; authorised with `.reducedAccuracy` → `.reduced`; else nil.
  - `final class LocationService: NSObject, CLLocationManagerDelegate` — configured per Global Constraints; `var onLocation: ((CLLocation) -> Void)?`, `var onAuthorizationChange: (() -> Void)?`, `func start()`, `func stop()`, `func requestPermission()`, `var permission: LocationStatus?` (calls `CLLocationManager.locationServicesEnabled()` off the main thread and caches it).
  - `@MainActor @Observable final class AppModel` — owns one `TripmeterCore` (created with `TripStore.load()`, calibration 1.0, filter on), `LocationService`, a serial save queue; `var now: Int64` refreshed every 100 ms by a `Timer` (drives the UI), a 1 s tick calling `core.tick` and saving; `func setActive(_ active: Bool)` (start/stop location; matches scene phase); `func execute(_ actions: Set<InputAction>)` (units KM/KM), `func toggleReversed()`, `func togglePaused()`; read-only `trips`, `speedMps`, `status: LocationStatus`; every mutation saves the returned snapshot off the main thread.

- [ ] **Step 1: Write the failing tests:**
  - `ClockTests.testClockIsMonotonicMs`: two reads 50 ms apart (`usleep(50_000)`) differ by 45...200.
  - `TripStoreTests.testRoundTrip` (temp dir; save a snapshot from `TripmeterCore(saved: nil, nowMs: 0).tick(nowMs: 1000)!`, load equals it), `testMissingFileLoadsNil`, `testCorruptFileLoadsNil` (write `"{not json"`).
  - `LocationMappingTests.testNegativeValuesBecomeNil` (`CLLocation(coordinate:altitude:horizontalAccuracy: -1, verticalAccuracy:course: -1, courseAccuracy: -1, speed: -1, speedAccuracy:timestamp:)` → all nil), `testValidValuesPass` (accuracy 5, speed 12.5, course 90, courseAccuracy 3), `testPermissionMapping` covering each case above.
- [ ] **Step 2:** `xcodebuild test ...` (Task 4 command) → FAIL (missing types).
- [ ] **Step 3:** Implement the five files.
- [ ] **Step 4:** `xcodebuild test ...` → PASS.
- [ ] **Step 5:** Commit `feat(ios): location, trip storage and app model on the shared core`.

---

### Task 6: iOS Average speed screen

**Files:**
- Create: `ios/Tripmeter/UI/AverageSpeedScreen.swift`, `UI/TripPanel.swift`, `UI/ValuePanel.swift`, `UI/TripToolbar.swift`, `UI/StatusBar.swift`, `UI/Theme.swift`
- Create: `ios/Tripmeter/Localizable.xcstrings`
- Modify: `ios/Tripmeter/TripmeterApp.swift`

**Interfaces:**
- Consumes: Task 5 `AppModel`; engine `Format.shared.trip(m:u:)`, `Format.shared.speed(mps:u:extraDecimal:)`, `DistanceUnit.km.label`, `SpeedUnit.kmh.label`, `HoldRepeat.shared.firesOnTick(i:)`, `HoldRepeat.shared.TICK_MS`, `Trip.distanceAt(r:)`, `Trip.averageSpeedMpsAt(r:)`.

Layout and behaviour (mirror `app/.../ui/modes/AverageSpeedMode.kt`, `components/Panels.kt`, `controls/TripToolbar.kt`, `StatusBar.kt`):
- Top to bottom: status bar (hidden when `.ok`), trips area weight 5, 1 pt line, [average speed | speed] row weight 3 with a 1 pt vertical line, toolbar with a 1 pt line above. Trips area: stacked when height > width, else side by side (read the size with `GeometryReader`), 1 pt line between.
- Trip panel: label (`trip_1`/`trip_2`) with flags `flag_stopped`, `flag_paused`, `flag_reversed` in the accent colour when set, the value `Format.trip(distanceAt(reading), KM)` as large as fits (monospaced digits, `minimumScaleFactor`), unit label, hint `hint_tap_reset` under Trip 1 and `hint_long_press_reset` under Trip 2.
- Average speed panel: `average_speed`, `Format.speed(trip2.averageSpeedMpsAt(reading), KMH, false)`; speed panel: `speed`, `Format.speed(model.speedMps, KMH, false)`; unit `km/h` label from `SpeedUnit`.
- `reading` = `core.reading(nowMs: model.now)`, re-evaluated on every 100 ms `now` change.
- Tap anywhere in trips/speed area → `execute([.resetTrip1])`; long-press (0.4 s) → `execute([.resetTrip2])` with `UIImpactFeedbackGenerator(style: .medium)`.
- Toolbar: `Reverse` (`reverse`) and `Pauze` (`pause`) toggles, accent colour when Trip 1's flag is set; `−` / `+`: release before 0.4 s → `MINUS_10` / `PLUS_10` once; held past 0.4 s → a `Task` ticking every `TICK_MS` from i = 0 applying `MINUS_100` / `PLUS_100` when `firesOnTick(i)`, cancelled on release, on drag leaving the button, and when the scene leaves `.active`. Min height 48 pt.
- Status bar: text/button per `StatusBar.kt` `messageFor` (`status_*` strings); button: `.notAsked` → `requestPermission()`; `.denied`, `.reduced`, `.disabled` → open `UIApplication.openSettingsURLString`.
- `Theme.swift`: label, accent, separator, warning bar colours taken from `app/.../ui/theme/Theme.kt` dark values.
- `TripmeterApp`: injects one `AppModel`; `scenePhase` → `model.setActive(phase == .active)` and `UIApplication.shared.isIdleTimerDisabled = (phase == .active)`.
- String Catalog: source language `nl`, keys `trip_1`, `trip_2`, `flag_stopped`, `flag_paused`, `flag_reversed`, `hint_tap_reset`, `hint_long_press_reset`, `speed`, `average_speed`, `reverse`, `pause`, `status_searching`, `status_location_off`, `status_enable`, `status_permission_denied`, `status_allow`, `status_precise_required`, `status_resolve`, `status_poor`, `status_unavailable`, values verbatim from `strings.xml`; set `developmentRegion = nl` and `knownRegions` in the project.

- [ ] **Step 1:** Implement the views.
- [ ] **Step 2:** `xcodebuild test ...` still PASS; build for an iPad simulator → BUILD SUCCEEDED.
- [ ] **Step 3: Simulated drive.** Boot `iPhone 18 Pro`, install and launch (`xcrun simctl install/launch booted io.github.jlieuw.tripmeter`), grant location (`xcrun simctl privacy booted grant location io.github.jlieuw.tripmeter`), set a moving location (`xcrun simctl location booted start --speed=20 52.0,5.0 52.01,5.0 52.02,5.01`). Screenshot (`xcrun simctl io booted screenshot`) after ~30 s: trips and speed non-zero, average speed shown. Terminate and relaunch: trips continue from saved values. Screenshot in landscape and on an iPad simulator for the side-by-side layout.
- [ ] **Step 4:** Commit `feat(ios): Average speed screen`.

---

### Task 7: Docs and final verification

**Files:**
- Modify: `docs/ACCEPTANCE.md` (an "iOS (milestone 1)" section listing the items that apply, with an iOS device/build table), `docs/DESIGN.md` (one line under Purpose: the iOS app follows this spec; milestone 1 covers Average speed only), `README.md` layout table (`ios/` row).

- [ ] **Step 1:** ACCEPTANCE iOS items, each one line: app installs and asks for location; trips/speed/average move while driving; a known 1.00 km stretch reads 1.00 ± 0.02 km; toolbar Reverse/Pauze/−/+ incl. hold-repeat and that a tap never fires a hold step; tap resets Trip 1, long-press resets Trip 2 with a buzz; swipe the app away mid-trip and reopen → trips continue with reversed/paused preserved; lock the phone 2 min mid-trip → elapsed time and average speed account for the locked time (distance during the lock is not counted: no background GPS yet); deny / reduce precision / turn off Location Services in Settings → status bar message and button; screen stays on; iPad portrait and landscape layouts.
- [ ] **Step 2:** Full verification: `./gradlew :engine:jvmTest :engine:iosSimulatorArm64Test :app:testDebugUnitTest :app:assembleDebug` and `xcodebuild test -project ios/Tripmeter.xcodeproj -scheme Tripmeter -destination 'platform=iOS Simulator,name=iPhone 18 Pro'` → both succeed; `git status` clean apart from the docs.
- [ ] **Step 3:** Commit `docs: iOS milestone 1 in README, DESIGN and ACCEPTANCE`.
