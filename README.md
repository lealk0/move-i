# Move-i

Native Android library for personal video collections. Kotlin, Jetpack Compose and Material 3. Android 8+ (API 26). Phones, tablets and handhelds.

## Plan for 1.0

1. Establish Move-i Classic, adaptive navigation and reproducible debug builds.
2. Build the offline browsing experience with clearly labelled fictional titles.
3. Add read-only folder access, incremental indexing and persistent storage.
4. Group local episodes and extract thumbnails offline. Fetch descriptions by season with explicit provider opt-in.
5. Play local files with Media3, save progress and evaluate LibVLC fallback.
6. Extend collections and metadata, then profile and test on hardware before release.

## Development

Install JDK 17, Android SDK 36 and build tools 35.0.0. Open this directory in Android Studio or set ANDROID_HOME and run:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On GitHub open Actions → Move-i Android → a successful run → Move-i-debug. Extract the ZIP before installing. These are test builds with temporary signing keys. Different keys can prevent in-place updates. Release signing remains separate.

No videos, personal data, service keys or production signing material belong in this repository. Project licensing is pending the owner's decision.

## Alpha 04 · Folder and file scraping

Choose Files → Connect TMDB. Use Scrape library or Scrape beside a folder. Automatic searches require opting in per folder. Tap a file to change the search, match related episodes or edit details and artwork offline. [Controls and privacy](docs/providers.md).

## Alpha 03 · Optional TMDB integration

Open Files → Connect TMDB. Test and save your API Read Access Token. Tap a file for a manual match or choose Match missing for all authorized folders. See [privacy and provider setup](docs/providers.md). Confirmed matches appear in Your library above the demo collection. Playback is still pending.

## Preview

This alpha opens a bilingual fictional collection marked DEMO. Search by genre, title, episode or year. Open a detail page to edit My list. Episode cards toggle watched state. Settings change language, hero visibility, poster size and spoiler protection. There are no video files in the demo collection.

[Architecture and checks](docs/architecture.md) · [Themes](docs/themes.md) · [Providers](docs/providers.md) · [Notices](NOTICE.md)

## Alpha 02 · Files / Archivos

Tap Files → Add folder, select an Android-accessible subfolder and confirm read access. The separate local index searches titles and paths. Scans walk nested folders on app launch or manual refresh. Unchanged document IDs, sizes, paths and timestamps reuse parsed fields. Failed scans keep previous records. Cancel stops between provider calls. Forget clears only that folder's index and read grant. Scanning never edits videos. Alpha 04 optionally consults TMDB after scans.

Use non-overlapping roots. Selecting both a folder and its child can display duplicates. A supported extension is a candidate, not proof the file is playable. Optional online matching was added in Alpha 03. See [benchmark and limits](docs/recognition.md).
