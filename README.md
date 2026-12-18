# SpaceCuriosity Android

Native Android app for SpaceCuriosity, built with Kotlin and Jetpack Compose. It brings the site's news, launch schedule, crew and tracking pages, and space discovery content into one app.

## Current release

- Version: `1.0.32`
- Android `versionCode`: `33`
- GitHub releases: [all releases](https://github.com/JaswanthKS/SpaceCuriosity-Android/releases) (the newest tag is `v1.0.15`; later builds go straight to Google Play)
- Minimum Android version: Android 8.0 (API 26)

## App sections

- **Home:** Latest stories, next launch, space stations, current crews, and tracking shortcuts.
- **News:** Article cards with featured images; stories open in the app.
- **Launches:** The next 100 upcoming launches from the AWS feed, with a **See the full schedule** button for the rest, and the Past tab's searchable archive. Tapping a launch (here, on Home or in a launch alert) opens a native launch page: countdown and launch window, mission, rocket specs and record, booster and crew when listed, launch provider, launch site and launch counts, with **View article** opening the launch's page on spacecuriosity.com. Every launch, past or upcoming, opens with its full record: the next 100 come from the live AWS feed and the rest from SpaceCuriosity's AWS launch library (`data.spacecuriosity.com/launches/library/`). The Upcoming list continues past the next 100 with every planned launch ("Further out"). The Past list holds all launches since 1957; its search and filters run on the phone over year files the app keeps and only downloads again when they change, so the website's server does no work (its archive search stays as a backup). Both tabs have the same filters as the website, behind a **Filters** button beside the search box: Upcoming by provider, rocket, launch site, country, launch year, status (scheduled, time unconfirmed, delayed or on hold, cancelled), dates and sort (soonest, latest, provider A–Z); Past by provider, year and month, exact dates, result (successful, failed, partial failure, other or unconfirmed) and sort (newest or oldest first). Active filters show as chips that can be removed one at a time, with **Clear filters** for all. Tapping the launch company opens its page: a cover photo, launch counts, every rocket and launch site it has used (active ones first, earlier ones under Show), its next launches and an About section.
- **Track:** a live map of the ISS and Tiangong (where each is now, its last and next orbit, and the night side), plus crew, station, satellite and Deep Space Network pages. Tapping the map opens the native tracker: switch stations, see the country or ocean below, speed, altitude, orbit time and inclination.
- **Explore:** Searchable directory of SpaceCuriosity pages, including a swipeable Solar System gallery.

## Design

The app uses a black-and-white Material 3 Expressive look on true black: white is the accent, cards are neutral greys, and only failed launches keep a colour. Headings, countdowns and big numbers use Space Grotesk (SIL Open Font License; the licence ships in `app/src/main/assets/licenses/`). Home opens with today's lead story, the next launch with a live countdown, people in orbit, the Deep Space Network, the space stations and a row of planets.

## Launch notifications

Launch alerts are sent by SpaceCuriosity's launch notifier on AWS (`SpaceCuriosityLaunchNotifier`, in the private `spacecuriosity-site` repository) through Firebase Cloud Messaging. It reads the launch mirror every minute and pushes to the topic `spacecuriosity_launches` 24 hours, 1 hour, 10 minutes and 1 minute before each launch with a published time, at the launch time, and when a launch moves by 10 minutes or more. Each push expires quickly, so a late one never arrives with a wrong countdown.

Turning on **Launch alerts** subscribes the phone to that topic. The phone shows each push with the real time left and opens the launch page when tapped; a later alert for the same launch replaces the earlier one. Delivery does not depend on Android alarms, so no "Alarms & reminders" access is needed. The card shows whether the phone is connected and when the last alert arrived; **Show sample alert** checks the notification category and **Reconnect** repeats the subscription.

Version 1.0.22 removes the on-phone reminders that 1.0.21 and earlier scheduled, the exact-alarm and boot permissions, and cancels any leftover alarms on first start. Notification permission, the Launch alerts category, Do Not Disturb and force-stopping the app can still block delivery.

## Data and caching

- News reads the Hostinger-generated `news.json` cache first and falls back to the WordPress posts API if the cache is unavailable. That file has no pictures, so each post's picture is looked up once through the WordPress API and kept on the phone; only new posts cause a lookup.
- News responses are cached in memory for ten minutes while moving between tabs.
- The launch feed, the news list and the crew count are also saved on the phone (`files/feed-cache/`). Screens show the saved copy at once and refresh it in the background, so starting the app does not wait for the network; a launch feed older than 30 minutes is labelled "Cached".
- Launch alerts are pushed by the AWS launch notifier. The launch list and the native launch page read the AWS launch feed (`data.spacecuriosity.com/launches/upcoming.json`), with the WordPress `launches.json` file as backup. Launches show as soon as the AWS feed arrives: the WordPress file's readiness and live flags are merged in if it answers within 1.5 seconds, or for the next screen if it is slower. The feed is kept in memory for five minutes. A launch page opens from the feed already loaded and refreshes after; a launch opened from the Past tab reads the launch library directly. The launch page keeps a few kilobytes per launch in memory and saves the launches a person opens, so an alert for a launch that has left the feed still opens.
- Explore refreshes the site page directory every 30 minutes.
- The live station map reads the website's own orbital-element cache (`/wp-json/spacecuriosity/v1/orbital-elements`, which asks CelesTrak at most every two hours for everyone) no more than every two hours and keeps the last copy on the phone. Each position is computed on the phone every second with SGP4, so the map itself makes no requests. The world map is the website tracker's 0.5° Natural Earth grid, stored in the app.
- The Android app does not call Launch Library, NASA, ESA, JPL, CelesTrak, or other provider APIs directly, and does not contain provider API keys.
- The app repository does not publish or modify the website.

The WordPress cache plugin and setup notes are in [`hostinger/spacecuriosity-mobile-cache`](hostinger/spacecuriosity-mobile-cache). The plugin refreshes `news.json`, `launch-schedule.html`, and `launches.json`; see its README for the Hostinger cron setup and cache intervals.

## Open in Android Studio

Open the `SpaceCuriosity-Android` folder in Android Studio and allow Gradle sync to finish. The project uses the Gradle 8.11.1 wrapper, Java 17, and Android SDK 36.

## Build and install a debug APK

From PowerShell, build the debug APK:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The APK is created at `app\build\outputs\apk\debug\app-debug.apk`. Install it on a connected device with:

```powershell
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

GitHub Actions runs the unit tests and builds the debug APK on pushes and pull requests. The launch alert workflow also checks the reminder logic and the mobile cache plugin.

## Build a Google Play app bundle

Play signing credentials must stay local. Create the root `keystore.properties` file and provide the upload keystore values required by `app/build.gradle.kts`. Keep the properties file and keystore out of Git.

Before preparing a new Play upload, update `versionCode` to a number never used in Play Console and set the matching `versionName` in `app/build.gradle.kts`.

Build the signed release bundle in PowerShell:

```powershell
.\gradlew.bat bundleRelease
```

The AAB is created at `app\build\outputs\bundle\release\app-release.aab`. GitHub Actions currently builds and tests the debug variant; it does not create a signed Play bundle.

If Windows cannot delete files during `clean`, close Android Studio, stop Gradle daemons, and rerun the bundle build without `clean`:

```powershell
.\gradlew.bat --stop
.\gradlew.bat bundleRelease
```

