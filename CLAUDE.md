# SARK Tripmeter

Tripmeter for SARK navigation rallies (Suriname): two trips, speed, average speed, rally clock on IPT0
time, liaison time controls with a secret-control schedule, GPS compass and ray diagrams, and route
measuring on a map (Constructie). Android is published on Google Play as "SARK Tripmeter" (name and
logo used with SARK's permission). An iOS version is being built.

## Read first

- `README.md`: layout, build, release, versioning, privacy.
- `docs/DESIGN.md`: how the app behaves. This is the spec for every platform.
- `docs/SARK-RULES.md`: the rally rules behind the features. Features must follow these, not generic
  rally assumptions.
- `docs/ACCEPTANCE.md`: on-device checklist (Android and iOS sections). `docs/KNOWN-ISSUES.md`.
- `docs/screenshots/`: the Android UI (Liaison, Kompas with ray diagram A, Kompas with rose).
- The UI is Dutch; texts are in `app/src/main/res/values/strings.xml` (reuse them on iOS).

## Layout

- `engine/`: Kotlin Multiplatform, no platform dependencies. All maths and state logic (odometer,
  trips, formatting, rally clock, liaison and schedule, calibration, compass, construction). Targets:
  JVM (used by Android) and iOS (`TripmeterEngine` framework).
- `app/`: Android (Jetpack Compose). `TripmeterRepository` wires GPS, trips and persistence.
- `ios/`: the iOS app: SwiftUI on top of `TripmeterEngine` (`Tripmeter.xcodeproj`, `Tripmeter/Core`, `Tripmeter/UI`).

## Build and test

- `./gradlew :engine:jvmTest :app:testDebugUnitTest :app:assembleDebug` (any OS, JDK 21).
- On macOS: `./gradlew :engine:iosSimulatorArm64Test` and
  `./gradlew :engine:assembleTripmeterEngineXCFramework`.
- `engine/src/jvmTest`: golden tests (`resources/golden`) pin the odometer's numbers;
  `JvmParityTest` proves the common helpers match the JVM originals. Never change golden values to
  make a test pass; a difference means the engine changed.
- There is no Android device on the development PC; on-device checks are done by the owner using
  `docs/ACCEPTANCE.md`.

## Rules

- Shared logic goes in `engine/src/commonMain`, with tests in `commonTest` (kotlin.test). Platform
  code only does UI, sensors, storage and system services. When the iOS app needs logic that still
  lives in `app/` (e.g. the trip and GPS orchestration in `TripmeterRepository`, `InputActions`,
  `BackgroundPolicy`), move it into the engine first, with tests, rather than rewriting it in Swift.
- No JVM-only APIs in `commonMain` (`java.*`, `String.format`, `Math`): use kotlinx-datetime,
  kotlin.time and the helpers in `Numbers.kt`/`Time.kt`. `./gradlew :engine:compileCommonMainKotlinMetadata`
  catches mistakes on any OS.
- Behaviour must match between Android and iOS, and must match `docs/DESIGN.md`. Update DESIGN.md (and
  ACCEPTANCE.md) in the same change as the behaviour.
- Commits: conventional commits (`feat:`, `fix:`, `docs:`, `build:`, `refactor:`), authored by the
  owner. No `Co-Authored-By` or other AI attribution lines in commits or pull requests.
- This repo is public. Never commit secrets or private files: signing keys and passwords,
  `app/google-services.json`, `GoogleService-Info.plist`, App Store Connect or Play service-account
  keys, `local.properties`. Only our own code and texts: no third-party documents (the SARK
  rulebook, rulings and routebooks stay outside the repo; `docs/SARK-RULES.md` is our summary) and
  no code taken from other apps.
- Releases: annotated `vX.Y.Z` tag on the release commit; Android versionCode = commit count.

## iOS port

Decided: same repo, shared engine, native SwiftUI UI (not Compose Multiplatform). The Xcode project
`ios/Tripmeter.xcodeproj` builds the engine through Gradle's `embedAndSignAppleFrameworkForXcode` in a
Run Script phase. Milestone 1 (the Average speed screen with live GPS) is done. The next milestones
follow the non-goals list in `docs/superpowers/specs/2026-12-19-ios-first-milestone-design.md`
(background GPS, rally clock, Liaison, Kompas, Constructie, side menu, Settings, Trips page,
calibration, theme, analytics, volume-key actions, App Store release).

Map the Android behaviour (details in DESIGN.md) to iOS:

| Android | iOS |
|---|---|
| Fused location, high accuracy, 50 ms interval, no distance filter | `CLLocationManager`, `kCLLocationAccuracyBestForNavigation`, `distanceFilter = kCLDistanceFilterNone`, `activityType = .automotiveNavigation` |
| `SystemClock.elapsedRealtime()` fix timestamps | `clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW)` (keeps counting during sleep, like elapsedRealtime), taken when the fix is processed |
| `Location.speed` / `bearing` / accuracy | `CLLocation.speed` / `course` / `horizontalAccuracy` / `courseAccuracy` (negative = invalid → null) |
| `GeomagneticField` declination | No public API: `CLHeading` true vs magnetic, or bundle a World Magnetic Model; the GPS course stays the heading source |
| Background GPS foreground service, stops after 10 min standstill | Background location mode (`allowsBackgroundLocationUpdates`), same `BackgroundPolicy` and `StandstillDetector` rules |
| Keep screen on while visible | `UIApplication.shared.isIdleTimerDisabled` |
| DataStore settings, `trips.json` (atomic write, fsync) | `UserDefaults` or files with the same JSON (`TripSnapshot`, `LiaisonState` are `@Serializable`) |
| Volume-key actions | No public API to capture the volume buttons; ask the owner before adding a workaround |
| Firebase Analytics (only when config present) | Firebase Analytics on iOS too, same events from `AnalyticsEvent`, only when `GoogleService-Info.plist` is present (not committed) |
| Camera/gallery/file image for Constructie | `PhotosPicker`, camera, `fileImporter` |

Decided: minimum iOS 17, bundle id `io.github.jlieuw.tripmeter`, paid Apple developer account,
iPhone and iPad. The app is built for SARK directly, so the App Store is covered. iOS gets the same
analytics as Android. The first App Store release has the complete Android feature set (all
milestones above); earlier milestones only go to test devices.
