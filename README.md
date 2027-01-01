<div align="center">

<img src="app/src/main/res/drawable-nodpi/spacecuriosity_logo.png" alt="Space Curiosity logo" width="140" height="140">

# Space Curiosity

**Space news, rocket launches and live space stations in one native Android app.**

[![Android build](https://github.com/JaswanthKS/SpaceCuriosity-Android/actions/workflows/android-build.yml/badge.svg?branch=main)](https://github.com/JaswanthKS/SpaceCuriosity-Android/actions/workflows/android-build.yml)
[![Latest release](https://img.shields.io/github/v/release/JaswanthKS/SpaceCuriosity-Android?style=flat-square)](https://github.com/JaswanthKS/SpaceCuriosity-Android/releases/latest)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)

</div>

## Overview

[Android build](app/build.gradle.kts) · **1.0.39** (code 40) · [Releases](https://github.com/JaswanthKS/SpaceCuriosity-Android/releases) · [Architecture](docs/ARCHITECTURE.md) · [Privacy policy](https://www.spacecuriosity.com/privacy-policy/)

The Android app for [spacecuriosity.com](https://www.spacecuriosity.com/). Follow the next launch with a live countdown and alerts, search every launch since 1957, see who is in space, and turn the ISS, Tiangong, Webb, Hubble and Voyager around in 3D. There's no account to create.

## Contents

- [Features](#features)
- [Launch alerts](#launch-alerts)
- [Privacy](#privacy)
- [Data and caching](#data-and-caching)
- [Design](#design)
- [Tech stack](#tech-stack)
- [Getting started](#getting-started)
- [Release build](#release-build)
- [Project layout](#project-layout)

## Features

### Home
- Today's lead story, the next launch with a live countdown, people in orbit, the Deep Space Network, the ISS and Tiangong with their crew, docked ships and latest arrival (a tap opens them in 3D) and more stories.
- The bell opens alert settings: launch alerts and new article alerts.

### News
- Latest stories with their pictures; stories open in the app.
- Bookmark a story to keep it under **Saved**.

### Launches
- **Upcoming:** the next 100 launches from the live feed, then every planned launch further out.
- **Past:** every launch since 1957, searched on the phone.
- **Filters**, the same as the website's: Upcoming by provider, rocket, launch site, country, year, status, dates and sort; Past by provider, year and month, dates, result and sort. Active filters show as chips you can remove one at a time.
- **Launch page:** countdown and window, mission, rocket specs and record, booster and crew when listed, provider, launch site and launch counts, and **View article** for the launch's page on spacecuriosity.com.
- **Company page:** cover photo, logo, launch counts, its next launches and an About section. Every rocket and launch site it has used is listed, active ones first. Tap a rocket to see all its launches, still to come and flown; upcoming flights filed under a rocket's plain name (no version yet) say so.

### Track
- A live map of the ISS and Tiangong: where each is now, its last and next orbit, and the night side.
- The native tracker: switch stations and see the country or ocean below, speed, altitude, orbit time and inclination.
- **Space stations:** the ships docked at the ISS and Tiangong and how long they have stayed, open ports, recent arrivals and departures, who is on board, and every module. **Explore in 3D**, or a tap on a docked ship, opens the 3D view.
- **Stations in 3D:** turn and zoom the ISS or Tiangong with every ship at its real port. Swipe the cards, or tap a ship, to fly to it. Works offline with the last saved docking data.
- **Who is in space:** everyone in orbit by station, with country and mission.
- **Spaceflight statistics:** launches, success rates, charts by year and month, the busiest companies, rockets, launch sites and countries, and records.
- The website's satellite tracker and Deep Space Network pages.

### Explore
- Search every SpaceCuriosity page.
- The Solar System row (Sun to Neptune, with Saturn's rings), telescopes and deeper-space pages.
- **Spacecraft:** where Voyager 1 and 2, New Horizons, Parker Solar Probe, Europa Clipper and Juno are now, and Cassini's mission, each with its 3D explorer.
- Tonight's sky, eclipses, exoplanets and orbital events.
- **Explore in 3D:** 60 spacecraft, rovers, telescopes, crew and cargo ships and both stations, on the phone and without internet. Filter by telescopes, rovers, planet, the Moon, the Sun and more. On Webb, Hubble, Voyager and the stations, tap a label to fly to a part, such as Webb's primary mirror.
- **About** at the bottom: the app version, send feedback, the privacy policy, how to delete your data, and the usage statistics switch.

### Widgets
- **Next launch.**
- **People in space:** everyone in orbit, and the crew and docked ships at each station.
- **ISS** and **Tiangong:** one station's crew, docked ships and latest arrival. A tap opens it in 3D.

## Launch alerts

- **Five alerts per launch:** 24 hours, 1 hour, 10 minutes and 1 minute before, and at launch time, for every launch with a published time.
- **Launch moved:** another alert when the time changes by 10 minutes or more.
- **Sent from AWS** through Firebase Cloud Messaging, so they don't depend on Android alarms or need "Alarms & reminders" access.
- **New articles:** a separate alert you can turn on or off.
- **If alerts don't arrive,** the alerts sheet shows whether the phone is connected, sends a sample and can reconnect. Notification permission, Do Not Disturb and force-stopping the app can still block them.

How they work: [Architecture](docs/ARCHITECTURE.md#launch-alerts) and [article alert setup](docs/FIREBASE-ARTICLE-NOTIFICATIONS.md).

## Privacy

- **No accounts.** Nothing to sign in to, and nothing personal is stored on a server by the app.
- **Usage statistics:** screen views go to Firebase Analytics. **Explore → About → Share usage statistics** turns that off and clears the analytics data stored on the phone.
- **Ads:** AdSense ads on spacecuriosity.com pages are served through Google's WebView API for Ads, the integration AdSense allows inside apps. The app doesn't use the advertising ID (the permission is removed from the manifest). Links that leave the site open in a Custom Tab.
- **Alerts:** a Firebase Cloud Messaging token, used only to deliver the alerts a person turns on. Turning alerts off or uninstalling the app removes it.
- [Privacy policy](https://www.spacecuriosity.com/privacy-policy/) · [Delete your data](https://apps.spacecuriosity.com/space-curiosity/delete-data/)

## Data and caching

| Data | Where it comes from |
| --- | --- |
| Launches | AWS launch feed, plus a library of every past and planned launch searched on the phone |
| News and crew | AWS copies of the website's files |
| Docked ships | AWS station feed, the same view the website shows |
| Station positions | Computed on the phone with SGP4 |
| 3D models | Built into the app, so they work offline |

- Screens show the copy saved on the phone at once, then refresh. An old launch feed is labelled "Cached".
- The website's server is only a fallback for these feeds, so they add almost no load to it.
- The app calls no space data provider directly and contains no provider API keys.

Files, refresh times and fallbacks are in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Design

A black-and-white Material 3 Expressive look on true black: white is the accent, cards are neutral greys, and only failed launches and the two stations (ISS blue, Tiangong orange) keep a colour. Headings, countdowns and big numbers use Space Grotesk (SIL Open Font License; the licence ships in `app/src/main/assets/licenses/`). Launch provider logos sit on a white badge, since most are made for light backgrounds.

## Tech stack

| Area | Choice |
| --- | --- |
| Language | Kotlin 2.3.20 |
| UI | Jetpack Compose, Material 3 |
| Images | Coil |
| Push | Firebase Cloud Messaging |
| Analytics | Firebase Analytics (can be turned off in the app) |
| Ads | Google Mobile Ads SDK, WebView API for Ads only |
| Links out | AndroidX Browser (Custom Tabs) |
| Orbits | SGP4, computed on the phone |
| 3D stations and spacecraft | three.js 0.187.0 in a web view, from the app's own files |
| Build | Android Gradle Plugin 8.9.1, Gradle 8.11.1, Java 17 |
| SDK | Min 26 (Android 8.0), target 36 |

## Getting started

1. Open the `SpaceCuriosity-Android` folder in Android Studio and let Gradle sync.
2. For alerts and analytics, put the Firebase config at `app/google-services.json`. The build applies the Google Services plugin only when that file exists.
3. Build and install a debug APK on a connected phone:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

The debug build uses the same app ID as the Play version, so uninstall the Play version from that phone first.

### Tests

```powershell
.\gradlew.bat testDebugUnitTest
```

`ScreenTest` draws the native pages with sample data and saves pictures in `app/build/screens`; `NavigationTest` taps through the app offline.

GitHub Actions runs the unit tests, builds the debug APK and checks the release code on every push and pull request. On `feature/` and `release/` branches it also builds the optimised release with a throwaway key, installs it on an emulator and taps through the app with live data (`.github/smoke`). The launch alert workflow also checks the alert logic and the cache plugin.

## Release build

Play signing stays local. Create `keystore.properties` in the project root with the upload keystore values `app/build.gradle.kts` reads, and keep it and the keystore out of Git.

Before every Play upload, raise `versionCode` to a number Play Console hasn't seen and set the matching `versionName` in `app/build.gradle.kts`. Then build the signed bundle:

```powershell
.\gradlew.bat bundleRelease
```

The bundle is at `app\build\outputs\bundle\release\app-release.aab`. GitHub Actions doesn't build signed bundles. Release builds are optimised with R8, so test the release (or its Play closed testing build), not only the debug APK.

If Windows can't delete files during a build, stop the Gradle daemons and build again:

```powershell
.\gradlew.bat --stop
.\gradlew.bat bundleRelease
```

## Project layout

```
app/src/main/java/com/spacecuriosity/app/
├── MainActivity.kt, SpaceCuriosityApplication.kt
├── UsageStats.kt        The usage statistics switch (Firebase Analytics on or off)
├── data/                Launch feed and library, statistics, companies, news, crew, stations, orbits, saved stories, on-phone cache
├── notifications/       Launch and article alerts (Firebase Cloud Messaging)
├── orbit/               SGP4 and the world map grid
├── ui/                  Home, News, Launches, Track, Explore, launch, company, station, crew and statistics pages, theme
└── widgets/             Next launch, people in space, and station widgets
docs/                    Architecture, article alert setup and the site pages the app covers
hostinger/               WordPress cache plugin
```
