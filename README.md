# Timeline

An offline Android app for pinning thoughts, events, phases and milestones to a timeline as cards.

## Status

Early build. The app opens to a start screen with two tabs and a side panel:

- **Zoomable Timeline** shows the last three months as a vertical line, with today at the top.
- **Memories** is a placeholder.
- **The side panel** has a placeholder for your timelines, and a setting for light mode, dark mode or the same as the phone.

Cards, storage, zoom, and export and import are not built yet.

## Build and test

You need JDK 17 or newer and the Android SDK with platform 37.1. Android Studio installs the SDK for you.

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
./gradlew lintDebug
```

GitHub Actions runs the same three tasks on every pull request and on pushes to `main` and `develop`, and attaches the debug APK to the run.

## Branches

Open pull requests into `develop`, not `main`.

## Decisions so far

The [requirements](https://claude.ai/artifact/LGZqmFUuXiXRmsWgEzkybG) and [tech stack options](https://claude.ai/artifact/SYZ2P4mpWjzqdXDr5hojzG) are not formally signed off. Until they are, the project uses the recommended answers:

| # | Assumed answer | Where it shows in the project |
| --- | --- | --- |
| D1 | Android 8.0 (API 26) is the oldest supported version | `minSdk` in `app/build.gradle.kts` |
| D4 | Android only | Project structure |
| D6 | No automatic cloud backup | `allowBackup` in `AndroidManifest.xml` |
| D7 | Build to Google Play's rules, so target Android 16 (API 36) | `targetSdk` in `app/build.gradle.kts` |
| D8 | Kotlin, Jetpack Compose and Room (Room arrives with storage) | `gradle/libs.versions.toml` |

The app is offline only, so it must not request the internet permission.
