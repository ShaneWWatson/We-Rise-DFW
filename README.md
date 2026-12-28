# We Rise DFW

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Platform: Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84.svg)
![Language: Kotlin](https://img.shields.io/badge/Kotlin-7F52FF.svg)

> **Translations:** [English](README.md) · [Español](README.es.md) · [العربية](README.ar.md) · [中文](README.zh.md)

An open-source Android app for the Dallas / Fort Worth area that surfaces nearby **food**, **clothing**, and **shelter** providers based on the user's current location. Built by
**We Rise DFW** (Shane W. Watson) and offered freely under the MIT License — see [LICENSE](LICENSE).

## Why

A lot of people in DFW — including those struggling with housing, food security, recovery, or sudden
displacement — don't have time, bandwidth, or a stable phone to dig through provider directories. We
Rise is meant to be a quick, low-friction way to see what's around them right now.

> **Looking for how to use the app?** See [USER_GUIDE.md](USER_GUIDE.md) — written for end users, no
> technical background required. This README is the developer-facing doc.

## Privacy first

- Location is read **only** when the user taps **Search** or **Find more online**.
- It is **never written to disk**, never logged, never sent to the Overpass API, and never shared with
  any app-added analytics provider.
- The local Room database stores only the cached list of providers (so the app keeps working
  offline). User location is not part of that cache.
- **Find more online** queries OpenStreetMap's Overpass API using the **fixed DFW bounding box**
  (`DfwBounds`), so zero user coordinates leave the device.
- Translations run on-device via Google ML Kit — provider text never leaves the phone for
  translation, and street addresses stay untranslated so maps navigation remains accurate. Note that
  Google's ML Kit SDK (`com.google.mlkit:translate`) includes its own diagnostic telemetry
  (`MlKitInitProvider` / `datatransport`) which may transmit technical diagnostics and usage metrics
  (device/app info, per-installation identifier, latency, error codes) to Google per the
  [ML Kit Android data disclosure](https://developers.google.com/ml-kit/android-data-disclosure).
- The other outbound network calls are OpenStreetMap map tiles, the explicit Overpass API query, and
  ML Kit's one-time language-model downloads.

## Features

- Three tabs: **Food**, **Clothing**, **Shelter**
- User-selectable search radius (1–25 miles)
- Faith-based providers marked with a cross icon, with a setting to include or exclude them
- Open / closed status: green dot when open now, red when closed, gray when hours are not listed
- Tap an address → opens in your default map app (hidden for confidential shelter entries)
- Tap a phone number → opens in your default dialer
- Tap a website → opens in your default browser (validated for `http`/`https`)
- Map (top half) with green/red/gray pins matching the current tab and OpenStreetMap attribution
- Black + red color scheme (Material 3 Dark)
- Hard-bounded to the DFW metro; outside that bounding box the map shows an "out of range" overlay
- **Find more online** button that pulls additional providers from OpenStreetMap and merges them
  into the local cache
- **Language picker** with ~59 languages, on-device translation via Google ML Kit (defaults to
  English)

## Tech stack

- Kotlin · AndroidX · classic XML views with ViewBinding (intentionally — keeps the binary small and
  the code accessible)
- Min SDK 24 (Android 7.0) · Target SDK 37 (Android 17)
- [OSMDroid](https://github.com/osmdroid/osmdroid) — map rendering, no API key
- [Room](https://developer.android.com/training/data-storage/room) — local cache database
- Platform `LocationManager` (via `LocationManagerCompat`) — one-shot location, no Google Play
  Services dependency for this code path
- [ML Kit Translation](https://developers.google.com/ml-kit/language/translation) — on-device
  translation
- [Overpass API](https://overpass-api.de/) — free OpenStreetMap query endpoint, used by the
  online-search button

## Project layout

```
app/src/main/java/com/riseup/werisedfw/
├── AppConstants.kt              // Shared constants (versioned user-agent, source tags, placeholders)
├── MainActivity.kt              // Map + tabs + search buttons
├── ServiceDetailActivity.kt     // Per-provider detail screen
├── WeRiseApplication.kt         // Application bootstrap (OSMDroid prefs & cacheDir)
├── data/
│   ├── AppDatabase.kt           // Room database + type converters
│   ├── DfwBounds.kt             // DFW bounding box
│   ├── SeedData.kt              // Bundled curated provider list
│   ├── Service.kt               // Service entity + Category enum (FOOD/CLOTHING/SHELTER)
│   └── ServiceDao.kt            // Service DAO (seed sync + online merge)
├── i18n/
│   ├── Languages.kt             // ML Kit-supported language catalogue
│   ├── TranslationCache.kt      // Room entity + DAO for cached translations
│   └── Translator.kt            // ML Kit translator + caching wrapper
├── location/
│   └── LocationProvider.kt      // One-shot location fetch (never persisted)
├── online/
│   └── OverpassRefresher.kt     // OpenStreetMap online search over fixed DfwBounds
├── ui/
│   ├── MainViewModel.kt         // Shared UI state & search orchestration
│   ├── PreferencesActivity.kt   // Settings host
│   ├── ServiceListAdapter.kt    // RecyclerView adapter
│   ├── ServiceListFragment.kt   // One tab's list
│   └── ServicePagerAdapter.kt   // ViewPager2 adapter
└── util/
    ├── DistanceUtil.kt          // Haversine helper
    ├── HoursParser.kt           // Open/closed/unknown parsing + pretty printing
    ├── ServiceFilter.kt         // Radius/faith filtering & category grouping
    └── UrlValidator.kt          // Safe http/https URL normalization
```

## Build & run

### Requirements

| Tool | Version |
| ---- | ------- |
| [Android Studio](https://developer.android.com/studio) | A recent release that supports Android Gradle Plugin 9.x |
| JDK | 17 or newer to start Gradle (Android Studio's bundled JDK works) |
| Android SDK | Platform 37 (Android 17) |
| Gradle | 9.9.4, via the included wrapper. Don't install it separately |

Gradle runs its own daemon on JDK 26. If that JDK isn't installed, Gradle downloads it
automatically the first time (see `gradle/gradle-daemon-jvm.properties`).

Library and plugin versions are pinned in `gradle/libs.versions.toml`.

### Android Studio

1. Clone the repository:
   ```bash
   git clone https://github.com/ShaneWWatson/We-Rise-DFW.git
   ```
2. In Android Studio, choose **File → Open** and select the `We-Rise-DFW` folder.
3. Let Gradle sync. The first sync downloads dependencies and can take a few minutes.
4. Pick a device or emulator running Android 7.0+ (API 24+) and press **Run**. Optimized for
   Android 17.

### Command line

From the project root (use `gradlew.bat` instead of `./gradlew` on Windows):

```bash
./gradlew assembleDebug          # build a debug APK → app/build/outputs/apk/debug/
./gradlew installDebug           # build and install on a connected device
./gradlew test                   # JVM unit tests
./gradlew lint                   # Android Lint
./gradlew connectedAndroidTest   # instrumented tests (needs a device or emulator)
```

If Gradle can't find the Android SDK, create `local.properties` in the project root with
`sdk.dir=/path/to/Android/sdk`. This file is git-ignored.

### Release builds

`./gradlew bundleRelease` builds a shrunk (R8) Android App Bundle. Signing keys are **not** in this
repository. Configure your own keystore locally and never commit it, or any `.apk` / `.aab` output.

## Adding more providers to the bundled list

Edit `app/src/main/java/com/riseup/werisedfw/data/SeedData.kt`. Each entry takes a stable `id`,
`name`, `category`, address, phone, hours, lat/lon, faith-based flag, blurb, and website. Hours
format is documented in `util/HoursParser.kt`. See
[CONTRIBUTING.md](CONTRIBUTING.md#adding-or-updating-providers) for the checklist.

## Translation

The Settings screen has a language picker with the ~59 languages Google ML Kit supports on-device.
Defaults to English (no translation).

When a user picks a non-English language for the first time, ML Kit downloads the corresponding
language model (one-time, ~10–30 MB). After that, translation runs entirely on-device. Translated
strings are cached in the local Room database keyed by `(language, source-text)` so each phrase only
goes through ML Kit once.

If you'd rather use a different translator (e.g. for languages outside ML Kit's set), implement the
`Translator` interface in `i18n/Translator.kt` and swap the constructor argument in
`TranslatorFactory.get()`.

## Online search

The **Find more online** button fires a query against the
OpenStreetMap [Overpass API](https://overpass-api.de/) for nodes, ways, and relations (`nwr`) tagged
`social_facility=food_bank | soup_kitchen | clothing_bank | shelter` (and a few related amenity
tags) inside the **fixed DFW bounding box** (`DfwBounds`). Results are mapped to the same `Service`
schema and merged into the local cache without overwriting bundled seed entries, so they show up in
the regular search and on the map alongside the bundled list.

The Overpass API is a free community resource. Because the query uses the fixed DFW bounding box,
no user coordinates are transmitted to `overpass-api.de`, and location is never persisted on the
device.

## Documentation

- [USER_GUIDE.md](USER_GUIDE.md) — end-user walkthrough (main screen, search flow, settings,
  privacy, troubleshooting).
- [README.md](README.md) — this file. Developer-facing.
- [CONTRIBUTING.md](CONTRIBUTING.md) — how to report bugs, set up a dev build, and open a pull
  request.
- [SECURITY.md](SECURITY.md) — how to report a vulnerability privately.
- [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) — community standards (Contributor Covenant 2.1).
- [LICENSE](LICENSE) — MIT license text.

## License

Released under the [MIT License](LICENSE). Copyright © 2026 Shane W Watson.

You are free to use, copy, modify, merge, publish, distribute, sublicense, and sell copies of the
software, provided you keep the copyright and license notice intact.

## Status

This is a personal open-source project offered **as-is**, with no warranty and no promise of
support, updates, or bug fixes. Pull requests are welcome but not guaranteed to be merged. See
[CONTRIBUTING.md](CONTRIBUTING.md) before opening one, and report security issues through
[SECURITY.md](SECURITY.md), not public issues.

## Acknowledgements

- The DFW providers in `SeedData.kt` are real organizations doing critical work. Please consider
  supporting them directly.
- Map data © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors.
- Translation models © Google, distributed under their ML Kit terms.

