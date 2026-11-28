# ScrollStop

**ScrollStop** is a 100% free, open-source, privacy-first Android app that helps eliminate mindless doomscrolling. Every feature is available locally on your device with no subscriptions, no ads, no analytics trackers, and no cloud accounts.

---

## Features

- **Unlimited App Protection**: Add any installed app on your phone for free.
- **Granular Shorts & Reels Blocking**: Detects short-form video feeds inside supported apps (such as YouTube Shorts and Instagram Reels) and steps you back out without blocking regular long-form content or messages.
- **Breathing Friction Overlay**: Displays a customizable pause countdown with a breathing animation before opening distracting apps (`5s` / `10s` / `20s` / `30s`).
- **Daily App Time Limits**: Uses Android `UsageStatsManager` to track today's usage per app and enforce daily time limits (`15m` / `30m` / `60m`).
- **Strict Mode (Anti-Bypass)**: Prevents impulsive force-stopping or uninstalling via Android Settings or Play Store while enabled, with a cooldown dialog before turning Strict Mode off.
- **Local Streaks & Stats**: Tracks your daily streak, loops stopped, and estimated time saved in an on-device Room SQLite database.

---

## Tech Stack

- **Language**: Kotlin
- **UI**: Jetpack Compose + Material 3
- **Database**: Room (`androidx.room`)
- **System APIs**: `AccessibilityService`, `WindowManager` (`TYPE_APPLICATION_OVERLAY`), `UsageStatsManager`

---

## Build & Run

1. Install [Android Studio](https://developer.android.com/studio).
2. Open the `ScrollStopApp` directory in Android Studio and wait for Gradle sync to finish.
3. Connect an Android device (API 26+) with **USB Debugging** enabled, or start an Android Emulator.
4. Click **Run** (`Shift+F10`).
5. Grant the three setup permissions shown on the dashboard:
   - **Accessibility Service** (detects Shorts/Reels and Strict Mode triggers)
   - **Display over other apps** (renders the breathing friction overlay)
   - **Usage Access** (calculates today's screen time for daily limits)

---

## License

Licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for details.
