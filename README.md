# Kishan Alarm Pro (Native Android)

**Kishan Alarm Pro** is a native Kotlin + Jetpack Compose smart alarm clock application built with Material Design 3, Room, DataStore, `AlarmManager`, CameraX, and Google ML Kit.

## Features

- **Reliable Native Alarms (`AlarmManager` + Foreground Service)**
  - Uses `AlarmManager.setAlarmClock` (with `setAndAllowWhileIdle` fallback) so alarms fire accurately even when the app is closed or the screen is locked.
  - Full-screen lock-screen wake activity (`AlarmRingingActivity`) with continuous `USAGE_ALARM` audio, vibration waveform, and screen-on wake lock.
  - Back button is blocked during an active alarm until the selected mission is completed.
  - Automatic alarm restoration via `BootReceiver` on device reboot (`BOOT_COMPLETED`), app update (`MY_PACKAGE_REPLACED`), time/timezone changes, and exact-alarm permission changes.
  - 12-hour AM/PM time pickers, live `"Rings in ..."` countdown, quick `Now +1m / +2m / +5m / +15m` buttons, repeat weekday bitmask, and specific-date scheduling.
- **Wake-Up Missions**
  - **Camera Exercise Detection (Free, ML Kit Pose + CameraX + Torch/Flashlight)**
    - Push-ups
    - Running (high-knees full-body + upper-body bounce/arm-swing fallback)
    - Sapata (sprawl / burpee cycle)
    - Squats
  - **Barcode / QR Scanner** (ML Kit Barcode Scanning + CameraX + Torch/Flashlight)
  - **Math Challenge** (custom keypad, multiple difficulties)
  - **Typing Challenge** (exact-match phrase typing with anti-paste and keyboard-safe scrolling)
  - **Walking Mission** (`TYPE_STEP_DETECTOR` / `TYPE_STEP_COUNTER` with accelerometer fallback)
  - **Shake Mission** (accelerometer threshold)
  - **Memory Matrix** (4-column matching grid)
  - **Photo Verification** (CameraX capture + perceptual dHash, RGB histogram, and ML Kit Image Labeling + Torch/Flashlight)
- **Sleep & Local Persistence**
  - Local storage with **Room** (`alarms`, `alarm_history`) and **DataStore** preferences.
  - Sleep schedule, weekly wake-up report, alarm history, and synthesized ambient sleep sounds (`SleepSoundService`).
  - Optional Google Sign-In + Firestore cloud backup (`CloudBackupRepository`).
- **Testing Pro-Gated Missions**
  - Photo Match, Memory Matrix, and two ambient sleep sounds are marked as Pro features (`isProOnly = true`).
  - When testing outside Google Play Console, open the **Pro** tab and toggle **Developer Testing Mode** to unlock them locally.

## Project Structure

- `app/src/main/java/com/example/MainActivity.kt` — App shell & adaptive Navigation Compose (`NavigationBar` / `NavigationRail`)
- `app/src/main/java/com/example/alarm/` — `AlarmScheduler`, `AlarmReceiver`, `AlarmService`, `AlarmRingingActivity`, `BootReceiver`
- `app/src/main/java/com/example/missions/` — Pose analyzer & counters (`Push-ups`, `Running`, `Sapata`, `Squats`), `PhotoMatcher`, Math/Typing generators
- `app/src/main/java/com/example/ui/screens/` — Home, Alarm Editor, Sleep Dashboard, Settings, Pro, and all Mission screens
- `app/src/main/java/com/example/data/` — Room database, DAOs, entities, repository, and DataStore settings
- `app/src/main/java/com/example/sleep/` — Foreground ambient sleep sound synthesizer
- `app/proguard-rules.pro` — R8/ProGuard keep rules for release builds

## Required Permissions

Declared in `app/src/main/AndroidManifest.xml`:
- `USE_EXACT_ALARM` / `SCHEDULE_EXACT_ALARM` (Android 12 and below)
- `USE_FULL_SCREEN_INTENT` (wake screen over lock screen)
- `POST_NOTIFICATIONS` (Android 13+)
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
- `WAKE_LOCK`, `VIBRATE`, `RECEIVE_BOOT_COMPLETED`
- `CAMERA` (barcode, photo verification, and camera exercise missions)
- `ACTIVITY_RECOGNITION` (walking step-sensor mission)
- `INTERNET` (optional Google Play Billing & Firebase cloud backup)

For best reliability on physical devices, grant **Notifications**, **Exact Alarms**, **Full-Screen Alerts**, and set **Battery** to **Unrestricted** from the dashboard banner.

## Build Instructions (Android Studio & CLI)

### Prerequisites
- **Android Studio** (latest stable, with bundled JDK 17+)
- Android SDK Platform **36** (automatically downloaded by Android Studio)
- Do **not** commit `local.properties` or signing keystores/passwords.

### Option A: Build Debug APK in Android Studio
1. Export or download this project ZIP and extract it locally.
2. Open Android Studio → **File → Open** → select the project root folder.
3. Wait for Gradle Sync to finish (it uses the bundled wrapper pinned to Gradle `9.3.1`).
4. Go to **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. Click **locate** in the notification to find:
   ```
   app/build/outputs/apk/debug/app-debug.apk
   ```

### Option B: Build Debug APK via Terminal
From the project root:
- **macOS / Linux:**
  ```bash
  ./gradlew assembleDebug
  ```
- **Windows:**
  ```bat
  gradlew.bat assembleDebug
  ```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`

### Option C: Build Signed Release APK (Recommended for Sharing)
1. In Android Studio, select **Build → Generate Signed App Bundle / APK...**
2. Choose **APK** → **Next**.
3. Create a new keystore (or select your existing `.jks` file), set passwords and alias.
4. Choose **release** build variant and finish.
5. Alternatively, configure `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables (see `app/build.gradle.kts`) and run `./gradlew assembleRelease`.

## Running Tests
```bash
./gradlew :app:testDebugUnitTest
```

## Sharing & Installing on Another Android Phone
1. Send the built `.apk` file (e.g., `app-debug.apk` or signed `app-release.apk`) via Google Drive, WhatsApp (as **Document**), Telegram, or USB cable.
2. On the receiving Android phone, tap the `.apk` file to open it.
3. If prompted, enable **Install unknown apps** for the file manager or messaging app.
4. Tap **Install**, then open **Kishan Alarm Pro** and grant the notification/alarm/battery permissions shown on the home banner.
