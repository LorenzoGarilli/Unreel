# Unreel

Android app that stops dumb scrolling: it closes YouTube Shorts, Instagram Reels and other
short-video viewers the moment they open, and can block whole apps. Counts the reels closed
and estimates the time saved.

- Per-app mode: **Free · No reels · Blocked**
- Works fully offline, no account, no tracking
- Uses Android's Accessibility service, limited to the supported apps

## Build

Requires JDK 17+ and the Android SDK (platform 36, build-tools 36).

```bash
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew assembleDebug          # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # unit tests + screenshot tour (app/build/screenshots/)
```

## Project layout

| Path | What |
|---|---|
| `app/src/main/java/app/unreel/data/AppCatalog.kt` | Supported apps and their detection rules |
| `app/src/main/java/app/unreel/service/` | Accessibility service, reel detector, banner |
| `app/src/main/java/app/unreel/ui/` | Compose UI (onboarding, home, settings, diagnostics, blocked screen) |
| `app/src/test/` | Detector, time-credit and catalog tests; Robolectric screenshot tour |
| `docs/overview/` | Visual overview page |

When adding an app, update the package list in `AppCatalog.kt`, `AndroidManifest.xml` (`<queries>`)
and `res/xml/accessibility_service_config.xml`; `CatalogConsistencyTest` checks they match.
