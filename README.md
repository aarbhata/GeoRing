# GeoRing

**GeoRing** is a privacy-first Android app that automatically switches your phone's ringer mode (**Vibrate**, **Silent**, or **Ring**) the moment you enter or leave your saved locations—such as classrooms, libraries, exam halls, offices, or home.

Built in Kotlin & Jetpack Compose with an obsidian-glass interface, zero cloud tracking, and full offline control.

---

## Features

- **Automatic Location-Based Ringer Switching:** Pin any location and choose whether your phone switches to **Vibrate**, **Silent**, or **Ring** when you arrive, plus a default mode when you leave all saved locations.
- **Stepped Trigger Radius Control:** Fine-tune each zone's trigger radius from **0 m to 250 m** in clean stepped increments (5 m, 10 m, and 25 m steps).
- **Passive Wi-Fi Boost (Indoor Accuracy):** Optionally record nearby Wi-Fi router fingerprints (BSSIDs) to improve indoor detection—phone Wi-Fi just needs to be ON, with no connection or login required.
- **Built-In Map Picker & Search:** Pin your current GPS position or search and drop a pin anywhere on the map.
- **Home Screen Widget:** View your active zone, live distance, and current ringer mode at a glance, with quick **Pause/Resume**, **Mode Switch Vibration**, and **Reset** controls.
- **Quick Settings Tile:** Pause or resume GeoRing directly from your Android Quick Settings shade.
- **5 Dynamic Obsidian Themes & Launcher Icons:** Switch between Red, Purple, Yellow, Green, and Dark Blue—syncing the UI, widget, notification icon, and app launcher icon.
- **Offline Backup & Transfer:** Export all your saved locations and preferences to a local `.json` file and import them seamlessly on a new phone.
- **Built-In Update Alerts:** Automatically checks GitHub Releases and notifies you inside the app whenever a new signed build is available.
- **In-App Feedback:** Send bug reports or suggestions directly from the About screen with unique ticket IDs.

---

## Download & Install

1. Open the [**Releases**](https://github.com/aarbhata/GeoRing/releases/latest) page on GitHub.
2. Download the latest `GeoRing-*.apk` file to your Android phone (Android 8.0+ required).
3. Tap the downloaded APK to install.
   - If Android asks for permission to install apps from your browser or file manager, tap **Settings** and enable **Allow from this source**.
4. Open **GeoRing** and grant the permissions listed on the **Permissions** tab:
   - **Location ("Allow all the time")** — required for automatic background switching.
   - **Do Not Disturb Access** — required to switch between Ring, Vibrate, and Silent.
   - **Notifications** — keeps GeoRing's lightweight foreground service alive reliably.
   - **Battery Optimization Exemption** — prevents aggressive OEM battery managers (Samsung, Xiaomi, OnePlus, Vivo, Oppo) from pausing GeoRing when the screen is off.

---

## Updating GeoRing

GeoRing checks GitHub Releases automatically and shows an **Update Available** banner on the Home screen whenever a newer build is published.

- Tap **Download** on the banner (or grab the latest APK from [Releases](https://github.com/aarbhata/GeoRing/releases/latest)).
- Install the new APK directly over your existing app—**all your saved locations and settings are preserved automatically**.

---

## Privacy & Local-First Design

- **100% On-Device Location:** Your saved locations, GPS coordinates, and Wi-Fi fingerprints stay strictly on your phone. GeoRing has no user accounts, no analytics trackers, and no cloud location database.
- **Network Usage:** Internet access is only used when you search locations in the Map Picker, submit optional feedback from the About screen, or when GeoRing checks GitHub Releases for a newer APK.

---

## Building From Source

### Requirements
- Android Studio (Ladybug or newer)
- JDK 17
- Android SDK **API 36** (`minSdk = 26`, `targetSdk = 36`)

### Steps
1. Clone this repository and open the project folder in Android Studio.
2. Let Gradle sync finish.
3. For a debug build on your phone, click **Run**.
4. For a release APK (`Build → Generate Signed App Bundle / APK → APK`):
   - Create and securely back up your own `.jks` signing keystore locally.
   - Never commit `.jks`, `.keystore`, or `keystore.properties` files (already ignored in `.gitignore`).

---

## Release Naming Convention

Releases follow Semantic Versioning (`vMAJOR.MINOR.PATCH`):
- `v1.0.x` — Bug fixes, phone/OS-specific compatibility fixes, and routine maintenance.
- `v1.x.0` — New features or major Android OS / SDK upgrades.
- `v2.0.0` — Major redesigns or breaking architectural changes.
- `-beta.x` / `-rc.x` — Pre-release testing builds before stable rollout.

---

## Author

**Prajwal R Bhat** — Bengaluru, India  
[GitHub](https://github.com/aarbhata) · [LinkedIn](https://www.linkedin.com/in/prajwalrbhat)
