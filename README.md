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

## Versioning

The version comes from git (`app/build.gradle.kts`): versionCode = number of commits, versionName =
the latest `v*` tag, e.g. `0.5.0` on the tagged commit, `0.5.0+3 (3078bce)` three commits later, with
`-dirty` for uncommitted changes. Release by tagging: `git tag v0.6.0 && git push origin v0.6.0`.
The installed version shows at the bottom of the side menu (tap to copy), or:
`adb shell dumpsys package io.github.jlieuw.tripmeter | grep version`.

## Privacy

The app has no internet permission. Location data stays on the device and Android cloud backup
is disabled. Map images on the Constructie page stay on the device unless you share or save them.
