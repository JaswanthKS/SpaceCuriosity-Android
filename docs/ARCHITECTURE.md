# Architecture

How the app gets its data, what it keeps on the phone and how alerts reach it. Features and build steps are in the [README](../README.md).

## Data and caching

- **App files on AWS** (`data.spacecuriosity.com/app/`): news with pictures, the site's launch flags, orbital elements and the crew list. The `SpaceCuriosityAppMirror` function in the private site repository copies them from the website every five minutes, so phones don't ask WordPress and the load on the website's server doesn't grow with the number of app users. News is kept in memory for ten minutes while moving between tabs.
- **If AWS fails,** screens keep the copy saved on the phone. Only a phone with nothing saved reads the website's static news and launch files. Pages opened in the web view load from the website, as in a browser.
- **Launches** come from the AWS launch feed (`data.spacecuriosity.com/launches/upcoming.json`). The site's readiness and live flags are merged in if they arrive within 1.5 seconds, or for the next screen if slower. The feed is kept in memory for five minutes.
- **Every other launch** comes from SpaceCuriosity's AWS launch library (`data.spacecuriosity.com/launches/library/`): the full upcoming list, one file per past year and one per company. The app keeps those files and only downloads them again when they change, so searches and filters run on the phone and the website's server does no work.
- **Saved on the phone** (`files/feed-cache/`): the launch feed, the news list and the crew count. Screens show the saved copy at once and refresh it in the background; a launch feed older than 30 minutes is labelled "Cached". The launches a person opens are saved too, so an alert for a launch that has left the feed still opens.
- **Why a launch failed** comes from `app/launch-reasons.json`: Launch Library's reasons and the ones added in WordPress (Tools > Launch updates). The app reads it only when a failed launch is opened, and at most every 30 minutes.
- **Space stations** come from the AWS station feed (`data.spacecuriosity.com/orbital/docking.json`), using the same view the website shows, with NASA-confirmed changes and administrator updates. **Who is in space** reads `app/crew.json`, which includes changes entered in WordPress (Tools > Crew updates). Both feeds are accepted for seven hours, like the website.
- **Stations in 3D** uses the same station feed. The viewer (three.js) and the 3D models are inside the app (`app/src/main/assets/station3d`, about 13 MB), and its web view refuses every other request. The models come from [spacecraft-models](https://github.com/JaswanthKS/spacecraft-models); credits are in `app/src/main/assets/licenses/`. A new kind of ship needs a model there, a line in `VehicleNames.model`, and a picture (`drawable-nodpi/ship_*.webp`) with a line in `shipPicture`; a new port needs a line in `viewer.js`. Webb, Hubble and Voyager come from NASA; what their cards say is in `SpaceModels.kt`, and where each part is in `viewer.js`.
- **Station widgets** read the same station and crew files every three hours, and show the saved copy without a connection. Home reads the station file too, at most every 10 minutes while the app is in use.
- **Statistics** are worked out on the phone from the launch library files, by the website's rules, with no extra requests.
- **Explore** uses the page list built into the app.
- **Station map:** the website's orbital elements (CelesTrak, asked at most every two hours for everyone) are read from AWS no more than every two hours and kept on the phone. Positions are computed on the phone every second with SGP4, so the map makes no requests. The map is the website tracker's: NASA day and city-light pictures blended along the real sunset line once a minute (`EarthMap`), stored in the app. Place names come from its 0.5° Natural Earth grid.
- The app doesn't call Launch Library, NASA, ESA, JPL, CelesTrak or other provider APIs directly, and contains no provider API keys. This repository doesn't publish or change the website.

The WordPress cache plugin and its setup notes are in [`hostinger/spacecuriosity-mobile-cache`](../hostinger/spacecuriosity-mobile-cache). It refreshes `news.json`, `launch-schedule.html` and `launches.json`. Which site pages the app covers is in [SITE_MAP.md](SITE_MAP.md).

## Launch alerts

Launch alerts are sent by SpaceCuriosity's launch notifier on AWS (`SpaceCuriosityLaunchNotifier`, in the private `spacecuriosity-site` repository) through Firebase Cloud Messaging. It reads the launch mirror every minute and pushes to the topic `spacecuriosity_launches` 24 hours, 1 hour, 10 minutes and 1 minute before each launch with a published time, at the launch time, and when a launch moves by 10 minutes or more. Each push expires quickly, so a late one never arrives with a wrong countdown.

Turning on **Launch alerts** subscribes the phone to that topic. The phone shows each push with the real time left and opens the launch page when tapped; a later alert for the same launch replaces the earlier one. Delivery doesn't depend on Android alarms, so no "Alarms & reminders" access is needed. The alerts sheet shows whether the phone is connected and when the last alert arrived; **Show sample alert** checks the notification category and **Reconnect** repeats the subscription. Notification permission, the Launch alerts category, Do Not Disturb and force-stopping the app can still block delivery.

New article alerts work the same way on the `spacecuriosity_news` topic, sent by the WordPress plugin: see [FIREBASE-ARTICLE-NOTIFICATIONS.md](FIREBASE-ARTICLE-NOTIFICATIONS.md).
