# SpaceCuriosity Mobile Cache for Hostinger

This WordPress plugin publishes three public files under `wp-content/uploads/spacecuriosity-mobile-cache/`:

- `news.json` — the ten latest published SpaceCuriosity posts, rendered as a small WordPress-compatible feed.
- `launch-schedule.html` — a snapshot of the public SpaceCuriosity launch schedule page.
- `launches.json` — precise, notification-ready launch times parsed from that same SpaceCuriosity schedule, including status only when the site publishes one.

The plugin refreshes all three files every 15 minutes. It reads news from the WordPress database and snapshots only `https://www.spacecuriosity.com/launch-schedule/`. It does not call third-party space APIs. If a refresh fails, it leaves the last successful file in place.

## Install

1. In WordPress Admin, open **Plugins → Add New Plugin → Upload Plugin**.
2. Upload `spacecuriosity-mobile-cache.zip`, then activate **SpaceCuriosity Mobile Cache**.
3. Activation seeds the files once. If the first launch-page snapshot times out, wait for the next scheduled run and check `wp-content/uploads/spacecuriosity-mobile-cache/` in Hostinger File Manager.
4. In Hostinger hPanel, open **Websites → Dashboard → Cron Jobs** and schedule `wp-cron.php` every five minutes so refreshes run even when the site has little visitor traffic. Hostinger documents PHP cron jobs for Web and Cloud hosting plans.

## Public file URLs

- `https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/news.json`
- `https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/launch-schedule.html`
- `https://www.spacecuriosity.com/wp-content/uploads/spacecuriosity-mobile-cache/launches.json`

The Android app uses these paths and falls back to the existing WordPress feed and launch page when a cache file is not present. Launch alerts read only `launches.json`; date-only or TBD launch entries are omitted from reminders.
