# SpaceCuriosity Android

A fresh Android project for SpaceCuriosity. It uses a native Kotlin and Jetpack Compose shell with a pure black AMOLED base, white text, and grayscale controls. The app is designed to keep the published site and its existing server-side data refreshes as the source of truth.

## Open in Android Studio

Open this folder (`SpaceCuriosity-Android`) as a project in Android Studio. Allow Gradle sync to install the Android Gradle Plugin and dependencies. The project targets Android 8.0 and newer; Pixel 7a is supported.

## Current app structure

- **Home:** SpaceCuriosity entry screen and the latest published stories.
- **News:** WordPress posts rendered in native cards; selecting one opens its article inside the app.
- **Launches:** Loads the existing SpaceCuriosity launch schedule page.
- **Track:** Opens SpaceCuriosity's crew, orbital, station, and DSN dashboards.
- **Explore:** Searchable directory of every published SpaceCuriosity page found during the site inventory.
- **AMOLED styling:** Native screens are black and grayscale. An in-app CSS layer keeps site pages on a black background and changes link text to grayscale while leaving photographs intact.

## Data and request policy

- The native article feed reads the Hostinger-generated `news.json` cache first and falls back to `https://www.spacecuriosity.com/wp-json/wp/v2/posts` if the cache is not installed yet.
- The feed keeps an in-memory ten-minute cache to avoid repeat requests while switching tabs.
- The Launches tab and directory entry load the current SpaceCuriosity launch schedule directly. The 15-minute `launches.json` cache remains the source for local launch-alert scheduling; the generated HTML snapshot is retained for compatibility.
- Every in-app website page uses WebView's normal HTTP cache validation, so the site can serve current page updates while still reusing responses the server marks fresh.
- Explore refreshes its page directory every 30 minutes, so new published pages are picked up sooner.
- The Android data layer contains no direct calls to Launch Library, NASA, ESA, JPL, CelesTrak, or other provider APIs, and no provider API keys.
- This project does not change or publish anything on the website.

## Hostinger cache

The current Android app opens the launch schedule live; it uses the cached `launches.json` only for launch-alert timing. News uses the cached feed first, then falls back to the WordPress API.

The WordPress plugin and installation notes are in [`hostinger/spacecuriosity-mobile-cache`](hostinger/spacecuriosity-mobile-cache). Upload the included plugin ZIP in WordPress Admin and activate it. Hostinger hPanel should run `wp-cron.php` every five minutes; the plugin refreshes `news.json`, `launch-schedule.html`, and `launches.json` every 15 minutes. News falls back to the WordPress API if its cached feed is unavailable. The Launches tab opens the live page, while launch reminders use `launches.json` and skip date-only or TBD entries.

## Build and test

The project includes a Gradle 8.11.1 wrapper. In PowerShell, sync dependencies and build the debug APK with:

```powershell
.\gradlew.bat --refresh-dependencies assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. To install and launch it on a connected device, use **Run** in Android Studio or `adb install -r app/build/outputs/apk/debug/app-debug.apk`, then launch **SpaceCuriosity**. Review the site screens on-device, especially the live maps and embedded content.

## Build a Google Play release

Set up the local upload-keystore values in the root `keystore.properties` file. That file and the keystore are ignored by Git; never commit signing credentials. Before each Play upload, use a new `versionCode` and update `versionName` in `app/build.gradle.kts`.

In PowerShell, build the signed app bundle with:

```powershell
.\\gradlew.bat bundleRelease
```

The bundle is written to `app/build/outputs/bundle/release/app-release.aab`. For a file-lock error during `clean`, close Android Studio, run `.\\gradlew.bat --stop`, then build with `bundleRelease` without `clean`.

For USB testing, keep USB debugging enabled and accept the Android prompt for this laptop when it appears. A browser permission is not needed.
