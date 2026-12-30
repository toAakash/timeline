# Timeline

An offline Android app for pinning thoughts, events, phases and milestones to a timeline as cards.

## Status

Early build. The app has four tabs (Timeline, Journal, Search, Memories), a button to add in the middle, and a side panel:

- **Timeline** shows the selected timeline as an infinite, zoomable vertical axis down the middle of the screen, with the past above and the future below. Calendar ticks (decades, years, months, days) adapt to the zoom, so they fall on round boundaries rather than on the cards themselves. Cards float to either side: a point card pins to its period and draws a connector to its card, while a range card draws a bar along the axis. Each card carries a date (or date span) kept at its own precision (day, week, month or year), a title, a type (thought, event, phase or milestone), an importance from 1 to 5, a colour theme, optional tags, an optional emoji icon, and notes; tapping a card expands it. Cards are clear glass in two sizes: importance 4 and 5 and favourites are big, and the rest are small with a photo that fades out behind the text. As the view steps out through day, week, month, year and multi-year zooms, each card shrinks one step past its importance — full card, then title only, then a dot, then folded into a "+N" count that zooms in when tapped — so the big things of a year remain while small ones recede; a quiet period still shows its top card, and when cards collide the more important ones keep their place. Drag or pinch to move and zoom, or use the zoom bar (Day, Week, Month, Year, Decade) and **Now** to jump back to today. Add a card with the **+** button, or by tapping an empty spot on the axis to add one at that date; tapping an existing card expands it, which offers to add another alongside.
- **Background:** the round photo button sets one photo for the whole timeline, or a photo for each range of dates. Panels, text and buttons take their colours from the photo.
- **Weather** moves over the photo: rain, snow, wind, leaves, blossom, fog and sun rays. It follows the season of your home country on the date on screen, from a table built into the app, or the weather set on a day card in Day view. **Homes** lists where you lived and when. It pauses in battery saver and when animations are off, and the side panel can turn it off.
- **Filters** on the timeline show every birthday, favourite, tag or person at any zoom, whatever the importance, and can be saved.
- **Cards** hold up to 100 photos, voice notes, people and links to other cards. Birthdays and anniversaries return every year, and any day card can have a reminder.
- **Journal** keeps daily entries with a mood, photos and voice notes, offers a question each day, and shows a year of moods. An entry can become a card.
- **Search** looks through all timelines and the journal.
- **Memories** opens with slides that play as stories, made from your own cards and journal: this day in earlier years, recaps of months and years, people, tags, favourites and more. Below them it lists this day in earlier years, what is happening, what comes next, and a few random cards.
- **Year in review** puts a year on one page to save as a PDF or an image. Two timelines can be compared side by side. A home screen widget shows a memory for today.
- **Profiles** say who or what each timeline is about, with an ID and a QR code to connect with someone. People can be related to the owner, and family shows as a tree.
- **Sharing** sends the cards that someone is tagged on to a nearby phone, or as a file that only they can open. The receiver reviews everything before it is added, a card sent again updates the one that is there, and private cards never leave the phone.
- **App lock** opens with a PIN, a fingerprint or a face. Deleted cards and entries stay in the trash for 30 days.
- **The side panel** lists your timelines and lets you switch between them, add a new one (a name and a birth or start date), export the current timeline or all of them to a file, import a bundle back, and choose light mode, dark mode or the same as the phone.

It ships with a built-in **India** timeline of cards from the freedom struggle to recent space missions, the careers of **Virat Kohli** and **MS Dhoni**, and the **Indian men's cricket team**, whose cards are tagged and linked with each other. Your timelines and cards are stored in a **Room** database and survive restarts and updates; data from the app's earlier SharedPreferences storage is migrated across on first launch. You can **export** one timeline or all of them to a single zip with photos and voice notes, with a password if you like, and **import** one back after a preview, choosing to replace or keep both when a timeline already exists; the bundle format is documented in [docs/bundle-format.md](docs/bundle-format.md), and the format of locked share files in [docs/share-format.md](docs/share-format.md). The app can also back itself up daily or weekly into a folder you pick.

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

- [1.0.4](docs/requirements/1.0.4.md): IDs, profiles, QR codes, locked sharing and the cricket team (built, not yet tried on a phone)
- [1.0.3](docs/requirements/1.0.3.md): search, filters, journal, people, links, reminders, app lock and full backups (built, not yet tried on a phone)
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

The app is offline only, so it must not request the internet permission. It asks for notifications (reminders), the microphone (voice notes), biometrics (app lock), starting after a reboot (to set reminders again), the camera (scanning QR codes) and nearby devices (sharing; location on Android 12 and older).
