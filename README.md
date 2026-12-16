# Aura TV Launcher

A fast, ad-free, cinematic custom launcher for Android TV & Google TV built with **Kotlin** and **Jetpack Compose** (`minSdk 24` / Android 7.0+, ~1.5 MB R8-minified release APK).

## Features

- **3 Live-Switchable Layouts:**
  - **Cinematic** — Hero spotlight header with smooth horizontal app shelves
  - **Minimal Dock** — Large ambient clock centerpiece with floating bottom dock
  - **Compact Grid** — Filterable multi-column app grid
- **Ambient Backdrop & Themes:** 6 curated dark themes (`Midnight Aurora`, `Cinema Amber`, `Oceanic Dusk`, `Crimson Noir`, `Emerald Mist`, `Carbon OLED`), adaptive radial focus glow extracted from app artwork via AndroidX Palette, dimming control, and **OLED Calm / Low-Power Mode**.
- **Custom App Icons, Banners & Renaming:** Hold **OK** or press **Menu** on any tile to customize its display name, pick from 6 studio banner backdrops, 10 vector studio emblems, 8 glow accent colors, or drop local PNG/JPG/WebP artwork into:
  - `/sdcard/Android/data/com.auratv.launcher/files/banners/<package>.png`
  - `/sdcard/Android/data/com.auratv.launcher/files/icons/<package>.png`
- **Organization & Navigation:** Favorites pinning, interactive Left/Right row reordering, smart auto-categorization (Streaming, Music, Games, Utilities), custom shelves, hidden-app vault, sideloaded mobile app support, D-pad Search keyboard, and filterable/sortable All Apps drawer.
- **Minimal Cinema Header & Living Room Controls:** Quiet 3-icon header with live **Open-Meteo weather** (no API key required) and **Now Playing** album art pill; quick controls drawer with media playback, Volume/Mute, 1-click **Ambient Mode** (launches Google Backdrop screensaver), Bluetooth audio, Display & Sound, HDMI/TV Inputs, RAM/Storage/LAN IP vitals, and System Settings.
- **Watch Next / Continue Watching:** Reads Android TV's `watch_next_program` provider when granted/available and deep-links straight into episodes & movies.
- **Zero-Brick Safety Architecture:** Never disables system apps on its own, includes an optional non-destructive Accessibility Home handler (`HomeButtonAccessibilityService`), local JSON backup/restore, and an automatic Safe Recovery Mode banner if consecutive startup crashes ever occur.

## Building Locally

Requires **JDK 17** and the **Android SDK** (`compileSdk 36`).

```bash
# Run unit tests
./gradlew testDebugUnitTest testReleaseUnitTest

# Build debug APK
./gradlew assembleDebug

# Build R8-minified release APK
./gradlew assembleRelease
```

### Release Signing (Optional)

Create an untracked `keystore.properties` in the project root (or set `AURATV_STORE_FILE`, `AURATV_STORE_PASS`, `AURATV_KEY_ALIAS`, `AURATV_KEY_PASS`):

```properties
storeFile=keystore/aura-release.jks
storePassword=your-store-password
keyAlias=auratv
keyPassword=your-key-password
```

## Installing on Android TV via ADB

```bash
adb connect <TV_IP>:5555

# Install or upgrade in-place (preserves your saved configuration)
adb install -r app/build/outputs/apk/release/app-release.apk

# Optional: enable live Now Playing track/album art metadata
adb shell cmd notification allow_listener com.auratv.launcher/com.auratv.launcher.media.NowPlayingListenerService

# Optional: set Aura TV as default Home launcher (when stock launcher is disabled or selectable)
adb shell cmd package set-home-activity com.auratv.launcher/.MainActivity
```

### Rollback / Safe Recovery

- If using the built-in Accessibility Home Handler, simply turn it off in **Android TV Settings → Accessibility**.
- To restore another installed launcher via ADB:
  ```bash
  adb shell cmd package set-home-activity <other.launcher.pkg>/.MainActivity
  ```
