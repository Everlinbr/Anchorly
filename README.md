# Anchorly

Anchorly is an open-source, offline-first Android focus and screen-time app. Focus sessions and usage information stay on your device. The app does not use accounts, analytics, or network access.

## Project

- Kotlin and Jetpack Compose
- MVVM architecture
- Room and coroutines/Flow for local data
- Minimum Android version: Android 8.0 (API 26)
- Application ID: `com.everlinbr.anchorly`
- License: GPL-3.0

## Privacy and permissions

- The app manifest does not declare `INTERNET` or `QUERY_ALL_PACKAGES`; app discovery uses a launcher-intent `<queries>` entry.
- Usage access and Accessibility are optional special settings. Their purpose is explained in the app before the settings screen opens.
- Usage history, app rules, and timer sessions remain local. Session start/end values are UTC epoch milliseconds, timer duration uses `elapsedRealtime`, and completed focus totals are calculated from sessions (breaks are excluded).
- The timer foreground service declares Android 14+ `specialUse` with a timer-specific reason. Boot handling pauses a saved session; it does not start a foreground service from the boot receiver.
- The Accessibility Service checks the foreground app and local visible labels to apply blocks. Calls, emergency features, and Settings are explicitly protected.
- Room schema export is enabled, and database changes use explicit, non-destructive migrations.

## Checks

```shell
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew :app:processDebugMainManifest
```

In Android Studio, review the **Merged Manifest** after processing to confirm no dependency contributes `android.permission.INTERNET`.

## Manual smoke test

Install on an API 26+ device or emulator. Start a 25-minute focus session and leave Anchorly; the ongoing timer notification should remain visible. Force-stop/reopen the app to confirm the persisted session recovers, and reboot a test device to confirm the session is paused with its last saved elapsed time rather than counted through downtime. Grant Usage Access to view today’s dashboard. In Apps, read the Accessibility explanation, enable Anchorly’s service, then select a user app or set a daily limit and confirm the block screen appears. Try calling, the emergency dialer, and Settings to confirm they remain accessible. Start strict mode to verify early ending and list edits are locked; request an emergency exit and verify its 60-second delay. If YouTube and Instagram are installed, verify Shorts/Reels feed matches and that unrelated screens are not blocked.

## Build

Open this directory in Android Studio and allow Gradle sync, or run:

```shell
./gradlew assembleDebug
```

Install the debug build on an API 26+ device or emulator from Android Studio.
