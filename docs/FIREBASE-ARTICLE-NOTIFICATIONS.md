# SpaceCuriosity article push notifications

Launch reminders are also FCM messages, sent by the AWS launch notifier to the `spacecuriosity_launches` topic (see [ARCHITECTURE.md](ARCHITECTURE.md#launch-alerts)). New-article alerts use Firebase Cloud Messaging (FCM), sent by the WordPress plugin when a post is published. SpaceCuriosity remains the only source for article and launch data; FCM only delivers the notification.

## Create the Firebase project

1. Open [Firebase Console](https://console.firebase.google.com/) and create a project for SpaceCuriosity.
2. Add an Android app with package name `com.spacecuriosity.app`.
3. Download `google-services.json` and place it at `app/google-services.json` in this Android project.
4. In Firebase Project Settings → Service accounts, generate a new private key JSON for the server. Keep that file private; do not put it in the Android project or Git.

The Android Gradle build applies the Google Services plugin when `app/google-services.json` exists. Firebase Cloud Messaging is included in the app. The **New article alerts** switch, in the alert settings opened from the bell on Home, appears when Firebase is configured; users must grant notification permission and turn the switch on to receive article pushes.

## Configure Hostinger WordPress

1. Upload the updated `hostinger/spacecuriosity-mobile-cache.zip` in **Plugins → Add New Plugin → Upload Plugin**, replacing the installed SpaceCuriosity Mobile Cache plugin.
2. In WordPress Admin, open **Settings → SpaceCuriosity Mobile Cache**.
3. Paste the Firebase service-account JSON and save. WordPress stores it in its settings database; never commit the key JSON file or paste it into the app.
4. Ensure the Firebase Cloud Messaging API is enabled for the project. If sends are rejected for permissions, grant the service account the Firebase Cloud Messaging API Admin role in the same Google Cloud project.

The plugin sends a high-priority data message to the `spacecuriosity_news` topic when an ordinary WordPress post transitions from a non-published state to Published. The app displays the alert itself after checking its local opt-in and Android notification permission. Re-editing an already published post does not send another automatic push. Version 1.3 retries temporary send failures twice and records the last successful send, last attempt, and any FCM error in **Settings → SpaceCuriosity Mobile Cache**. The admin-only button can send the latest published article alert to every opted-in app device. The alert settings show whether Firebase confirmed the device's topic subscription; a failed subscription leaves the switch off and shows a retryable error.

After a successful server send, open the Android app once and check the **New article alerts** status in the alert settings (the bell on Home). If the switch says alerts are active but a device still receives nothing, confirm Android's notification permission and the app's notification channel are enabled in system settings. The plugin's last-success timestamp confirms FCM accepted the push, not that a device displayed it.

## Build and publish the app

After adding `app/google-services.json`, sync Gradle and build a new signed release bundle. Increment `versionCode` before uploading it to Play Console. Do not publish a build made without the Firebase config; its article alert switch remains unavailable.

