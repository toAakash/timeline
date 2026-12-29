# Timeline

An offline Android app for pinning thoughts, events, phases and milestones to a timeline as cards.

## Status

Early build. The app opens to a start screen with a bottom navigation bar and a side panel:

- **Timeline** shows the selected timeline as an infinite, zoomable vertical axis down the middle of the screen, with the past above and the future below. Calendar ticks (decades, years, months, days) adapt to the zoom, so they fall on round boundaries rather than on the cards themselves. Cards float to either side: a point card pins to its period and draws a connector to its card, while a range card draws a bar along the axis. Each card carries a date (or date span) kept at its own precision (day, week, month or year), a title, a type (thought, event, phase or milestone), an importance from 1 to 5 shown as dots, a colour theme, optional tags, an optional emoji icon, and notes; tapping a card expands it. As the view steps out through day, week, month, year and multi-year zooms, each card shrinks one step past its importance — full card, then title only, then a dot, then folded into a "+N" count that zooms in when tapped — so the big things of a year remain while small ones recede; a quiet period still shows its top card, and when cards collide the more important ones keep their place. Drag or pinch to move and zoom, or use the zoom bar (Day, Week, Month, Year, Decade) and **Now** to jump back to today. Add a card with the **+** button, or by tapping an empty spot on the axis to add one at that date; tapping an existing card expands it, which offers to add another alongside.
- **Background:** the round photo button sets one photo for the whole timeline, or a photo for each range of dates. Panels, text and buttons take their colours from the photo.
- **Weather** moves over the photo: rain, snow, wind, leaves, blossom, fog and sun rays. It follows the season of your home country on the date on screen, from a table built into the app, or the weather set on a day card in Day view. **Homes** lists where you lived and when. It pauses in battery saver and when animations are off, and the side panel can turn it off.
- **Memories** is a placeholder.
- **The side panel** lists your timelines and lets you switch between them, add a new one (a name and a birth or start date), export the current timeline or all of them to a file, import a bundle back, and choose light mode, dark mode or the same as the phone.

It ships with a built-in **India** timeline of cards from the freedom struggle to recent space missions. Your timelines and cards are stored in a **Room** database and survive restarts and updates; data from the app's earlier SharedPreferences storage is migrated across on first launch. You can **export** one timeline or all of them to a single JSON bundle (saved or shared anywhere you choose) and **import** one back after a preview, choosing to replace or keep both when a timeline already exists; the bundle format is documented in [docs/bundle-format.md](docs/bundle-format.md). Gallery images, search, reminders, recurring cards, and the 30-day trash are not built yet.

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

## Requirements by release

- [1.0.2](docs/requirements/1.0.2.md): photo backgrounds, homes and moving weather (built, not yet tried on a phone)

## Decisions so far

The [requirements](https://claude.ai/artifact/LGZqmFUuXiXRmsWgEzkybG) and [tech stack options](https://claude.ai/artifact/SYZ2P4mpWjzqdXDr5hojzG) are not formally signed off. Until they are, the project uses the recommended answers:

| # | Assumed answer | Where it shows in the project |
| --- | --- | --- |
| D1 | Android 8.0 (API 26) is the oldest supported version | `minSdk` in `app/build.gradle.kts` |
| D4 | Android only | Project structure |
| D6 | No automatic cloud backup | `allowBackup` in `AndroidManifest.xml` |
| D7 | Build to Google Play's rules, so target Android 16 (API 36) | `targetSdk` in `app/build.gradle.kts` |
| D8 | Kotlin, Jetpack Compose and Room | `gradle/libs.versions.toml`, `data/TimelineDatabase.kt` |

The app is offline only, so it must not request the internet permission.
