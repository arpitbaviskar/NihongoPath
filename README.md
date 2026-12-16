# Japan Companion for Android

An offline-first Android starter app for a daily Japanese flashcard and personal expense tracking.

## What it includes

- A home-screen widget with one Japanese word, kana, romaji, and a Reveal/Hide flashcard button. The word rotates daily from a small beginner vocabulary set.
- Manual expense entry and monthly totals.
- Budget notifications when logged spending crosses 80%, 90%, or 100% of the ₹15,000 monthly cap.
- Bank transaction import through Android's Share menu or paste field. The app looks for a debited/spent amount, shows a confirmation dialog, and only then saves it.
- Expense data stored locally in app preferences. The app does not request SMS inbox access or send data to a server.

## SMS import behavior

Open a bank transaction SMS in the Messages app and choose **Share**, then **Japan Companion**. Confirm the detected amount before saving. If your Messages app does not offer Share, copy the text and paste it into the app. Android and Google Play restrict broad SMS access, so this app does not silently read incoming messages.

## Build with GitHub Actions

1. Create a GitHub repository and upload the contents of this project folder to its root. Include the `.github/workflows/build-apk.yml` file.
2. Push the files to the `main` branch. The workflow also supports a manual run from the repository's **Actions** tab using **Build Android APK → Run workflow**.
3. Open the completed workflow run and download the `JapanCompanion-debug-apk` artifact.
4. Extract the artifact ZIP, install `app-debug.apk` on your phone, then add the **Japan Companion** widget from the launcher's widget picker.

The workflow installs Java 17, Android SDK 35, and Gradle 8.7 on a GitHub-hosted Linux runner. It produces a debug APK for personal testing, not a signed Play Store release. The project uses Android Gradle Plugin 8.5.2 and Kotlin 2.0.20.

## Current scope

This is a source project, not a signed APK. The word list is a small starter set. The budget is fixed at ₹15,000 for now, and the monthly total follows the device's local calendar.
