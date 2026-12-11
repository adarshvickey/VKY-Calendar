# VKY Calendar

A clean, offline-first Android calendar app.

## Features
- Month calendar with a daily agenda
- Create, edit and delete events
- Event notes and local device storage
- Reminder notification scheduled 10 minutes before an event (where Android permits alarms and notifications)
- Dark interface
- APK built automatically by GitHub Actions

## Download the APK
1. Open the **Actions** tab in this repository.
2. Select the latest successful **Build VKY Calendar APK** run.
3. Under **Artifacts**, download **VKY-Calendar-debug-apk**.
4. Extract the ZIP and install `app-debug.apk` on your Android device. You may need to allow installs from your browser/file manager.

## Build
Requires JDK 17, Android SDK platform 35, and Gradle 8.9.
Run `gradle assembleDebug`.

Events are stored locally on the device. This first version does not sync with Google Calendar.
