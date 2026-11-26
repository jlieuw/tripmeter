# Rally Tripmeter

A personal Android tripmeter for navigation rallies: two trips, speed, average speed,
rally clock, liaison time controls and calibration, built for glanceable use in a car.

## Project layout

| Path | What it is |
|---|---|
| `engine/` | Pure Kotlin/JVM module (`io.github.jlieuw.tripmeter.engine`): distance engine, trips, formatting, rally clock, liaison and calibration maths. No Android dependencies; fast unit tests. |
| `app/` | Android app (`io.github.jlieuw.tripmeter.app`, applicationId `io.github.jlieuw.tripmeter`): Jetpack Compose UI, GPS, settings, trip persistence, background GPS service. |
| `docs/DESIGN.md` | How the app behaves (screens, distance measurement, controls, Constructie page). |
| `docs/ACCEPTANCE.md` | On-device test checklist. |
| `docs/KNOWN-ISSUES.md` | Known minor issues deferred to later iterations. |

## Build

Requirements: JDK 21 and the Android SDK (platform 35, build-tools 35.0.0).

- Create `local.properties` with `sdk.dir=<path to your Android SDK>` (not committed).
- `gradle.properties` pins `org.gradle.java.home` to a local JDK 21 path; change it for your machine
  or remove it if `JAVA_HOME` already points to JDK 21.

```
./gradlew :engine:test :app:testDebugUnitTest :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Privacy

The app has no internet permission. Location data stays on the device and Android cloud backup
is disabled. Map images on the Constructie page stay on the device unless you share or save them.
