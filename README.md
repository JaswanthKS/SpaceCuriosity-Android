# SpaceCuriosity Android

Native Android app for [spacecuriosity.com](https://www.spacecuriosity.com/), built with Kotlin and Jetpack Compose. It brings the site's news, launch schedule and archive, crew and station tracking, and space pages into one app.

**1.0.37** (code 38) · [Releases](https://github.com/JaswanthKS/SpaceCuriosity-Android/releases) · Android 8.0 (API 26) and later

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
- **Explore in 3D:** Webb, Hubble, Voyager and both stations. Swipe the cards or tap a label to fly to a part, such as Webb's primary mirror or Voyager's Golden Record.
- **About** at the bottom: the app version, send feedback, the privacy policy, how to delete your data, and the usage statistics switch.

### Widgets
- **Next launch.**
- **People in space:** everyone in orbit, and the crew and docked ships at each station.
- **ISS** and **Tiangong:** one station's crew, docked ships and latest arrival. A tap opens it in 3D.

## Launch alerts

Launch alerts are sent by SpaceCuriosity's launch notifier on AWS (`SpaceCuriosityLaunchNotifier`, in the private `spacecuriosity-site` repository) through Firebase Cloud Messaging. It reads the launch mirror every minute and pushes to the topic `spacecuriosity_launches` 24 hours, 1 hour, 10 minutes and 1 minute before each launch with a published time, at the launch time, and when a launch moves by 10 minutes or more. Each push expires quickly, so a late one never arrives with a wrong countdown.

Turning on **Launch alerts** subscribes the phone to that topic. The phone shows each push with the real time left and opens the launch page when tapped; a later alert for the same launch replaces the earlier one. Delivery doesn't depend on Android alarms, so no "Alarms & reminders" access is needed. The alerts sheet shows whether the phone is connected and when the last alert arrived; **Show sample alert** checks the notification category and **Reconnect** repeats the subscription. Notification permission, the Launch alerts category, Do Not Disturb and force-stopping the app can still block delivery.

New article alerts work the same way on the `spacecuriosity_news` topic, sent by the WordPress plugin: see [docs/FIREBASE-ARTICLE-NOTIFICATIONS.md](docs/FIREBASE-ARTICLE-NOTIFICATIONS.md).

## Privacy

- **No accounts.** Nothing to sign in to, and nothing personal is stored on a server by the app.
- **Usage statistics:** screen views go to Firebase Analytics. **Explore → About → Share usage statistics** turns that off and clears the analytics data stored on the phone.
- **Ads:** AdSense ads on spacecuriosity.com pages are served through Google's WebView API for Ads, the integration AdSense allows inside apps. The app doesn't use the advertising ID (the permission is removed from the manifest). Links that leave the site open in a Custom Tab.
- **Alerts:** a Firebase Cloud Messaging token, used only to deliver the alerts a person turns on. Turning alerts off or uninstalling the app removes it.
- [Privacy policy](https://www.spacecuriosity.com/privacy-policy/) · [Delete your data](https://apps.spacecuriosity.com/space-curiosity/delete-data/)

## Data and caching

- **App files on AWS** (`data.spacecuriosity.com/app/`): news with pictures, the site's launch flags, orbital elements and the crew list. The `SpaceCuriosityAppMirror` function in the private site repository copies them from the website every five minutes, so phones don't ask WordPress and the load on the website's server doesn't grow with the number of app users. News is kept in memory for ten minutes while moving between tabs.
- **If AWS fails,** screens keep the copy saved on the phone. Only a phone with nothing saved reads the website's static news and launch files. Pages opened in the web view load from the website, as in a browser.
- **Launches** come from the AWS launch feed (`data.spacecuriosity.com/launches/upcoming.json`). The site's readiness and live flags are merged in if they arrive within 1.5 seconds, or for the next screen if slower. The feed is kept in memory for five minutes.
- **Every other launch** comes from SpaceCuriosity's AWS launch library (`data.spacecuriosity.com/launches/library/`): the full upcoming list, one file per past year and one per company. The app keeps those files and only downloads them again when they change, so searches and filters run on the phone and the website's server does no work.
- **Saved on the phone** (`files/feed-cache/`): the launch feed, the news list and the crew count. Screens show the saved copy at once and refresh it in the background; a launch feed older than 30 minutes is labelled "Cached". The launches a person opens are saved too, so an alert for a launch that has left the feed still opens.
- **Space stations** come from the AWS station feed (`data.spacecuriosity.com/orbital/docking.json`), using the same view the website shows, with NASA-confirmed changes and administrator updates. **Who is in space** reads `app/crew.json`, which includes changes entered in WordPress (Tools > Crew updates). Both feeds are accepted for seven hours, like the website.
- **Stations in 3D** uses the same station feed. The viewer (three.js) and the 3D models are inside the app (`app/src/main/assets/station3d`, about 13 MB), and its web view refuses every other request. The models come from [spacecraft-models](https://github.com/JaswanthKS/spacecraft-models); credits are in `app/src/main/assets/licenses/`. A new kind of ship needs a model there, a line in `VehicleNames.model`, and a picture (`drawable-nodpi/ship_*.webp`) with a line in `shipPicture`; a new port needs a line in `viewer.js`. Webb, Hubble and Voyager come from NASA; what their cards say is in `SpaceModels.kt`, and where each part is in `viewer.js`.
- **Station widgets** read the same station and crew files every three hours, and show the saved copy without a connection. Home reads the station file too, at most every 10 minutes while the app is in use.
- **Statistics** are worked out on the phone from the launch library files, by the website's rules, with no extra requests.
- **Explore** uses the page list built into the app.
- **Station map:** the website's orbital elements (CelesTrak, asked at most every two hours for everyone) are read from AWS no more than every two hours and kept on the phone. Positions are computed on the phone every second with SGP4, so the map makes no requests. The map is the website tracker's: NASA day and city-light pictures blended along the real sunset line once a minute (`EarthMap`), stored in the app. Place names come from its 0.5° Natural Earth grid.
- The app doesn't call Launch Library, NASA, ESA, JPL, CelesTrak or other provider APIs directly, and contains no provider API keys. This repository doesn't publish or change the website.

The WordPress cache plugin and its setup notes are in [`hostinger/spacecuriosity-mobile-cache`](hostinger/spacecuriosity-mobile-cache). It refreshes `news.json`, `launch-schedule.html` and `launches.json`. Which site pages the app covers is in [docs/SITE_MAP.md](docs/SITE_MAP.md).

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
docs/                    Article alert setup and the site pages the app covers
hostinger/               WordPress cache plugin
```
