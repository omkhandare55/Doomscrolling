# Step-by-Step Guide: Building & Publishing ScrollStop Open Source

Follow these steps once Android Studio finishes downloading.

---

## Phase 1: Install Android Studio & Build the App

1. **Install Android Studio**
   - Run the installer and keep default components checked (**Android SDK**, **Android SDK Platform**, **Android Virtual Device**).
   - Finish the First Run Setup Wizard so it downloads the Android SDK.

2. **Open the Project**
   - Finish Android Studio's initial SDK Setup Wizard first (so `platforms` and `build-tools` finish downloading into your Android SDK folder).
   - Click **Open** in Android Studio.
   - Select: `C:\Users\omkh4\Downloads\scroll_stop\ScrollStopApp`
   - Wait for Gradle sync at the bottom right to finish (the project is already pre-configured with **Gradle 9.9.3** and **AGP 9.5.3**, which match Android Studio 2026.2.2's JDK 25). If Android Studio prompts to install Android SDK Platform 35, accept and let it install.

3. **Run on Your Android Phone (Recommended)**
   - On your phone: **Settings -> About phone -> tap "Build number" 7 times** to unlock Developer Options.
   - Go to **Settings -> Developer options -> enable USB debugging**.
   - Plug your phone into your PC via USB and tap **Allow** on the phone prompt.
   - Select your phone in Android Studio's top device dropdown and press **Run (Green Play button)**.

4. **Test All Permissions & Mechanics**
   - Open **ScrollStop** on your phone and tap all 3 setup buttons:
     1. **Enable Accessibility Service** -> Downloaded apps -> **ScrollStop** -> Turn ON. *(Note: On Android 13+, if Android blocks Accessibility for sideloaded apps, go to Phone Settings -> Apps -> ScrollStop -> tap the `⋮` top-right menu -> **Allow restricted settings**.)*
     2. **Grant Overlay Permission** -> Turn ON **Allow display over other apps**.
     3. **Grant Usage Access** -> Select **ScrollStop** -> Permit usage access.
   - Test opening YouTube Shorts or Instagram Reels to verify ejection + breathing overlay!
   - *(Tip: If YouTube/Instagram updates its UI and Shorts aren't caught, inspect the live view IDs using Android Studio's **Layout Inspector** or `adb shell uiautomator dump` and add the new IDs inside `ScrollStopAccessibilityService.kt`.)*

---

## Phase 2: Build a Release APK to Share

1. In Android Studio, click **Build -> Generate Signed App Bundle / APK**.
2. Choose **APK** -> **Next**.
3. Click **Create new...** to make a signing keystore (save the `.jks` file **outside** `ScrollStopApp`, e.g., in `C:\Users\omkh4\scrollstop-release.jks`, and remember your passwords!).
4. Choose **release** build variant -> **Create**.
5. Your installable APK will be created at `ScrollStopApp\app\release\app-release.apk`.

---

## Phase 3: Push Cleanly to GitHub (Open Source)

**CRITICAL RULE:** Never initialize Git in `scroll_stop\`. Only push the `ScrollStopApp\` folder so your reference APKs and `jadx` files stay strictly local on your PC.

1. Create a new **empty** repository on GitHub (e.g., `scrollstop-android`) — do NOT initialize with README/License on GitHub since we already created `README.md`, `LICENSE` (GPL-3.0), and `.gitignore`.
2. Open PowerShell inside `C:\Users\omkh4\Downloads\scroll_stop\ScrollStopApp` and run:
   ```powershell
   cd C:\Users\omkh4\Downloads\scroll_stop\ScrollStopApp
   git init
   git status
   ```
   *(Verify with `git status` that ONLY source files, `README.md`, `LICENSE`, `.gitignore`, and Gradle config are listed — NO `.apk` or `.jks` files!)*
3. Commit and push:
   ```powershell
   git add .
   git commit -m "Initial open-source release of ScrollStop"
   git branch -M main
   git remote add origin https://github.com/YOUR_USERNAME/scrollstop-android.git
   git push -u origin main
   ```
4. **Publish Downloadable APK on GitHub Releases:**
   - Go to your GitHub repo -> **Releases -> Draft a new release**.
   - Tag `v1.0.0`, attach your signed `app-release.apk`, and click **Publish release**.

---

## Phase 4 (Optional): Submit to F-Droid / IzzyOnDroid

- Because ScrollStop uses zero proprietary Google Play Services, zero ads, and zero trackers, it is already structured for open-source distribution on **IzzyOnDroid** or **F-Droid**.
- The Gradle wrapper (`gradlew`, `gradlew.bat`, and `gradle/wrapper/gradle-wrapper.jar`) is already included and committed (not ignored by `.gitignore`), which is required for F-Droid reproducible builds.
