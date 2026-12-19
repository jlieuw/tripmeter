# SARK Tripmeter

A personal tripmeter for navigation rallies (Android; iOS in progress): two trips, speed, average speed,
rally clock, liaison time controls and calibration, built for glanceable use in a car.

## Project layout

| Path | What it is |
|---|---|
| `engine/` | Kotlin Multiplatform module (`io.github.jlieuw.tripmeter.engine`): distance engine, trips, formatting, rally clock, liaison and calibration maths. No platform dependencies (`commonMain`); used by Android through its JVM target and by iOS as the `TripmeterEngine` framework. Fast unit tests (`commonTest`, plus JVM-only golden and parity tests in `jvmTest`). |
| `app/` | Android app (`io.github.jlieuw.tripmeter.app`, applicationId `io.github.jlieuw.tripmeter`): Jetpack Compose UI, GPS, settings, trip persistence, background GPS service. |
| `ios/` | iOS app (`Tripmeter.xcodeproj`, bundle id `io.github.jlieuw.tripmeter`): SwiftUI UI, CoreLocation, trip storage, on top of the engine. Milestone 1 shows the Average speed screen. |
| `docs/DESIGN.md` | How the app behaves (screens, distance measurement, controls, Constructie page). |
| `docs/ACCEPTANCE.md` | On-device test checklist. |
| `docs/KNOWN-ISSUES.md` | Known minor issues deferred to later iterations. |
| `docs/SARK-RULES.md` | The SARK rules and rulings the features are built on, summarised. |
| `docs/screenshots/` | Screenshots of the Android app. |
| `CLAUDE.md` | Working notes for coding agents: rules, conventions and the iOS port plan. |

## Build

Requirements: JDK 21 and the Android SDK (platform 36; the build installs it when missing).

- Create `local.properties` with `sdk.dir=<path to your Android SDK>` (not committed).
- Gradle runs on an installed JDK 21 (`gradle/gradle-daemon-jvm.properties`), whatever `JAVA_HOME`
  points to; it finds the usual install locations by itself.

```
./gradlew :engine:jvmTest :app:testDebugUnitTest :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### iOS (macOS only)

The iOS app is in progress. The engine builds for iOS on a Mac with Xcode; on other systems Gradle
skips the iOS targets.

```
./gradlew :engine:iosSimulatorArm64Test                # engine tests on the iOS simulator
./gradlew :engine:assembleTripmeterEngineXCFramework   # TripmeterEngine.xcframework for Xcode
```

The app is the Xcode project `ios/Tripmeter.xcodeproj` (SwiftUI, iOS 17, iPhone and iPad).
Requirements: Xcode and JDK 21. Open the project in Xcode and run the `Tripmeter` scheme; its
"Build engine" script phase runs `./gradlew :engine:embedAndSignAppleFrameworkForXcode`, so the
engine is rebuilt with the app. The script uses `JAVA_HOME` when set, otherwise
`/usr/libexec/java_home -v 21`, otherwise Homebrew's `/opt/homebrew/opt/openjdk@21`. The engine has
Apple Silicon targets only (no `iosX64` target), so simulator builds are arm64 only and need an Apple
silicon Mac.

Simulator builds need no signing. For a device, give Xcode your Apple developer Team ID in a local
file that is not committed:

```
cp ios/Local.xcconfig.template ios/Local.xcconfig   # then set DEVELOPMENT_TEAM
```

Tests from the command line:

```
xcodebuild test -project ios/Tripmeter.xcodeproj -scheme Tripmeter -destination 'platform=iOS Simulator,name=iPhone 18 Pro'
```

## Release (Google Play)

1. Create the upload key once, outside the repo, and back it up:
   `keytool -genkeypair -v -keystore "%USERPROFILE%\.android-keys\tripmeter-upload.jks" -alias upload -keyalg RSA -keysize 2048 -validity 10000`
2. Add to `~/.gradle/gradle.properties` (your user's, not the project's):
   ```
   TRIPMETER_UPLOAD_STORE_FILE=C:/Users/<you>/.android-keys/tripmeter-upload.jks
   TRIPMETER_UPLOAD_STORE_PASSWORD=...
   TRIPMETER_UPLOAD_KEY_ALIAS=upload
   TRIPMETER_UPLOAD_KEY_PASSWORD=...
   ```
3. Tag the release (`git tag v0.6.0`), then `./gradlew :app:bundleRelease` and upload
   `app/build/outputs/bundle/release/app-release.aab` (Play App Signing holds the final app key).

Without these properties the release bundle is built unsigned.

## Versioning

The version comes from git (`app/build.gradle.kts`): versionCode = number of commits, versionName =
the latest `v*` tag, e.g. `0.5.0` on the tagged commit, `0.5.0+3 (3078bce)` three commits later, with
`-dirty` for uncommitted changes. Release by tagging: `git tag v0.6.0 && git push origin v0.6.0`.
The installed version shows at the bottom of the side menu (tap to copy), or:
`adb shell dumpsys package io.github.jlieuw.tripmeter | grep version`.

## Privacy

Privacy policy (also used for Google Play): https://jlieuw.github.io/tripmeter/privacy/ (source: `docs/privacy/index.html`).

Location, routes, times and distances stay on the device; Android cloud backup is disabled. Map
images on the Constructie page stay on the device unless you share or save them.

The app sends anonymous usage analytics (Google Analytics for Firebase): screens opened and feature
events without values, no advertising ID. On by default, switch in Instellingen › Privacy. The
Firebase config `app/google-services.json` is not in the repo; without it the app builds and sends
nothing.
