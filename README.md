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

- The native article feed requests only `https://www.spacecuriosity.com/wp-json/wp/v2/posts`.
- The feed keeps an in-memory ten-minute cache to avoid repeat requests while switching tabs.
- Interactive pages load from `www.spacecuriosity.com`, so launch, crew, orbital, rover, and DSN information continues to use the existing SpaceCuriosity website and its cache behavior.
- The Android data layer contains no direct calls to Launch Library, NASA, ESA, JPL, CelesTrak, or other provider APIs, and no provider API keys.
- This project does not change or publish anything on the website.

## Build and test

The project includes a Gradle 8.10.2 wrapper. In PowerShell, sync dependencies and build the debug APK with:

```powershell
.\gradlew.bat --refresh-dependencies assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. To install and launch it on a connected device, use **Run** in Android Studio or `adb install -r app/build/outputs/apk/debug/app-debug.apk`, then launch **SpaceCuriosity**. Review the site screens on-device, especially the live maps and embedded content.

For USB testing, keep USB debugging enabled and accept the Android prompt for this laptop when it appears. A browser permission is not needed.
