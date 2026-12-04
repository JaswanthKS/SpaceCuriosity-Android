# SpaceCuriosity Mobile Cache for Hostinger

This WordPress plugin publishes three public files under `wp-content/uploads/spacecuriosity-mobile-cache/` and can send a Firebase push when a new SpaceCuriosity article is published:

- `news.json` — the ten latest published SpaceCuriosity posts, rendered as a small WordPress-compatible feed.
- `launch-schedule.html` — a snapshot of the public SpaceCuriosity launch schedule page.
- `launches.json` — precise, notification-ready launch times parsed from that same SpaceCuriosity schedule, including independent target precision, readiness, countdown eligibility, status, launch windows, and provider update timestamps when the site publishes them.

The plugin refreshes all three files every 15 minutes. It reads news from the WordPress database and snapshots only `https://www.spacecuriosity.com/launch-schedule/`. It does not call third-party space APIs. If a refresh fails, it leaves the last successful file in place. Firebase is used only as a delivery service for article notifications; the app continues to read SpaceCuriosity content from this site.

## Article push notifications

The app subscribes with the user's permission to the `spacecuriosity_news` Firebase topic and confirms success in the Home screen. On the first transition of a public WordPress post to Published, this plugin sends its title, short excerpt, and article URL to that topic as a high-priority data message. The Android app displays it only when the user has enabled alerts and granted notification permission. Temporary FCM errors are retried twice, five minutes apart. Existing article edits do not send another automatic notification. App users who have not enabled article alerts do not subscribe to the topic.

The WordPress settings page reports the last send attempt, last successful send, and FCM error details. Its **Send the latest article alert now** button sends the newest published article to all opted-in app devices; use it only when that alert is intended.

To configure the server sender, create a Firebase service-account JSON key and open **Settings → SpaceCuriosity Mobile Cache** in WordPress Admin. Paste the JSON into the settings page and save it. The plugin keeps the credentials in the site's WordPress settings and sends through FCM HTTP v1. Never put the service-account key in the Android app, a public folder, or Git.

## Update an existing installation

Upload this ZIP in **Plugins → Add New Plugin → Upload Plugin** and choose **Replace current with uploaded** when WordPress offers it. This release is version **1.3.4**, distinguishable from earlier packages. It preserves PEM key line breaks when saving and sends data-only article alerts so the app can display the article title and excerpt in the notification.3.1 package. Do not delete the existing plugin first; its saved Firebase settings are stored in WordPress.

## Install

1. In WordPress Admin, open **Plugins → Add New Plugin → Upload Plugin**.
2. Upload `spacecuriosity-mobile-cache.zip`, then activate **SpaceCuriosity Mobile Cache**.
3. Activation seeds the files once. If the first launch-page snapshot times out, wait for the next scheduled run and check `wp-content/uploads/spacecuriosity-mobile-cache/` in Hostinger File Manager.
4. In Hostinger hPanel, open **Websites → Dashboard → Cron Jobs** and schedule `wp-cron.php` every five minutes so refreshes run even when the site has little visitor traffic. Hostinger documents PHP cron jobs for Web and Cloud hosting plans.

## Public file URLs

- `https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/news.json`
- `https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/launch-schedule.html`
- `https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/launches.json`

The Android app uses these paths and falls back to the existing WordPress feed and launch page when a cache file is not present. Launch alerts read only `launches.json`. Published target time precision is independent of launch readiness; countdown reminders require an explicit GO state and `countdown_eligible=true`. Holds, postponements, scrubs, cancellations, in-flight, successful, and failed launches suppress countdown reminders. A coalesced refresh follows launch-cache updates without adding Launch Library API requests. The app rejects stale feeds and revalidates the latest feed before each reminder.

Firebase Android setup and WordPress credential steps are documented in [`docs/FIREBASE-ARTICLE-NOTIFICATIONS.md`](../../docs/FIREBASE-ARTICLE-NOTIFICATIONS.md).
