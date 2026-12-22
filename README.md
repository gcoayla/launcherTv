# Aura TV Launcher

A fast, ad-free, cinematic custom launcher for Android TV & Google TV built with **Kotlin** and **Jetpack Compose** (`minSdk 24` / Android 7.0+, **1.58 MB** R8-minified release APK, **~35–42 MB** RAM footprint).

## Live Feature Previews

### Layouts, Card Styles & Auto Time-of-Day Themes
![Layouts and Themes Demo](docs/media/demo-layouts-themes.gif)

### Glassmorphic Now Playing Bar, Sleep Timer, Living Room Controls & Remote Shortcuts
![Living Room Controls and Remote Shortcuts Demo](docs/media/demo-controls-shortcuts.gif)

## Screenshots

| Cinematic Home | Minimal Dock |
| :---: | :---: |
| ![Cinematic Home](docs/media/home-cinematic.png) | ![Minimal Dock](docs/media/home-minimal-dock.png) |

| Square Tiles & Now Playing Bar | Compact Grid |
| :---: | :---: |
| ![Square Tiles and Now Playing Bar](docs/media/home-square-tiles.png) | ![Compact Grid](docs/media/home-compact-grid.png) |

| Living Room Controls & Sleep Timer | Auto Time-of-Day Themes |
| :---: | :---: |
| ![Quick Controls and Sleep Timer](docs/media/quick-controls-sleep.png) | ![Auto Time-of-Day Themes](docs/media/customize-time-of-day.png) |

| Custom Remote Shortcuts | Built-in D-Pad Keyboard |
| :---: | :---: |
| ![Custom Remote Shortcuts](docs/media/remote-shortcuts.png) | ![D-Pad Remote Keyboard](docs/media/custom-keyboard.png) |

---

## Features

- **3 Live-Switchable Layouts & Frosted Pearl Spark Pins:**
  - **Cinematic** — Hero spotlight header with smooth horizontal app shelves and Back-to-top focus jump
  - **Minimal Dock** — Large ambient centerpiece clock with floating bottom dock
  - **Compact Grid** — Filterable multi-column app grid
  - Theme-adaptive **Frosted Pearl Spark** pinned badges on app tiles (automatically hidden inside the Favorites shelf and Minimal Dock to keep pinned rows uncluttered)
- **Auto Time-of-Day Themes & Custom Wallpapers:**
  - Automatically shifts moods across **Day (06:00–17:59)**, **Evening (18:00–21:59)**, and **Late Night (22:00–05:59)** (enabled by default, every slot configurable across 6 curated dark themes: `Midnight Aurora`, `Cinema Amber`, `Oceanic Dusk`, `Crimson Noir`, `Emerald Mist`, `Carbon OLED`).
  - Adaptive radial focus glow extracted from app artwork via AndroidX Palette, colored focus halo around active tiles, backdrop dimming, and **OLED Calm / Low-Power Mode**.
  - **Local Custom Wallpapers & Slideshow:** Drop PNG/JPG/WebP images into `/sdcard/Android/data/com.auratv.launcher/files/wallpapers/` to pick them in **Customize → Style** or enable 5-minute smooth crossfade rotation.
- **Sleep Timer (Ambient Mode or Power Off TV):**
  - 1-tap `15m / 30m / 45m / 60m / 90m` timer with `+15m` extend, compact header countdown badge (`🌙 28m`), 60-second warning toast, safe media pause, and choice between **Enter Ambient Mode** (Google Backdrop) or **Power Off TV** (via the optional non-destructive Accessibility handler on Android 9+).
  - Continues counting down cleanly even while streaming in Netflix, YouTube, or other apps.
- **Custom Remote Shortcuts:**
  - Bind **Red, Green, Yellow, Blue, Channel Up/Down, Info, Favorites/Star, and Menu** remote keys in **Customize → Remote** to Living Room Controls, Customize, Search, All Apps, TV Inputs, Ambient Mode, Sleep Timer (+30m), OLED Calm toggle, System Settings, or **launch any installed app directly**.
- **Custom App Icons, Banners & Renaming:**
  - Hold **OK** or press **Menu** on any tile to rename it, pick from 6 studio banner backdrops, 10 vector studio emblems, 8 glow accent colors, or drop local PNG/JPG/WebP artwork into:
    - `/sdcard/Android/data/com.auratv.launcher/files/banners/<package>.png`
    - `/sdcard/Android/data/com.auratv.launcher/files/icons/<package>.png`
- **Minimal Cinema Header & Worldwide Weather:**
  - Quiet 3-zone header with live **Open-Meteo weather** (no API key, automatic zero-permission HTTPS IP geolocation with persistent manual city override and an **Auto (IP)** toggle in **Customize → Header**, plus day/night/rain/storm/snow/fog icons), a centered **glassmorphic Now Playing media bar** (album art + track/artist opens the playing app directly, plus inline **Previous / Play-Pause / Next** D-pad controls without opening any drawer), active **Sleep Timer** badge, and minute-aligned clock.
  - Built-in D-pad keyboards for **Custom Header Title**, **Custom Shelf Names**, and **Weather City Search**.
- **Instant Return-to-Home & Bilingual Support:**
  - Optimistic frame-0 Home hydration (persisted config snapshot, compact app index, and micro-WebP tile artwork cache with priority top-row loading plus frosted glass skeleton shelves on first-ever launch) eliminates loading spinners even after Android's `lowmemorykiller` reclaims background processes on low-RAM TVs.
  - Foreground-gated background polling (zero idle polling while streaming), minute-aligned clock tickers, event-driven app refresh via `PackageChangeReceiver`, and automatic **English & Spanish (`es`)** localization.
- **Watch Next / Continue Watching:**
  - Reads Android TV's `watch_next_program` provider when available and safely deep-links straight into episodes & movies with validated, package-pinned intents.
- **Zero-Brick Safety & Portable Backups:**
  - Never disables system apps on its own, includes an optional non-destructive Accessibility handler (`HomeButtonAccessibilityService`), automatic DataStore corruption self-recovery, hold-OK release carryover guard (prevents accidental launches when opening Quick Actions), portable JSON backup/restore in `/sdcard/Android/data/com.auratv.launcher/files/backups/aura_tv_backup.json`, and an isolated Safe Recovery Mode banner if startup crashes ever occur.

---

## Performance & Footprint

Measured on real 1080p Android TV hardware (1.8 GB RAM, Android 10) and compared against other launchers on the market:

| Metric | Aura TV (`v1.2.7`) | Typical Lightweight 3rd-Party Launchers | Typical Stock / OEM TV Launchers |
| :--- | :---: | :---: | :---: |
| **Installed Package Size** | **1.58 MB** (`1,617 KB`, R8-minified) | ~8–18 MB | ~20–47+ MB (launcher + feed/companion stack) |
| **Runtime RAM (PSS)** | **~35–42 MB** (~2% of a 1.8 GB TV) | ~45–75 MB | ~120–320 MB |
| **Cold Start / Warm Home Return** | **~500 ms** (instant cached frame-0) / **< 50 ms** | ~600–1,000 ms / < 100 ms | ~1.5–4+ s (remote feed reloads) |
| **Background Polling While Streaming** | **0** (paused automatically in `onStop()`) | Low | Continuous ad, trailer & recommendation sync |
| **Ads, Telemetry & Play Services Bloat** | **None** (HTTPS-only; optional Open-Meteo weather & Auto IP lookup) | None–Low | Heavy sponsored rows & analytics |

### Why It Stays Fast on Low-RAM TVs
- **Zero bundled native UI engine:** Compiled directly to R8-shrunk Kotlin + Jetpack Compose with no cross-platform runtime binaries or ad SDKs.
- **Instant optimistic Home cache:** Keeps a lightweight config mirror, ~5 KB app index, and micro-WebP tile artwork cache in `cacheDir` with priority top-row hydration so returning Home after a low-RAM background kill never blocks on a loading spinner.
- **Foreground-gated work:** Periodic weather/status checks and wallpaper rotation stop completely the moment you switch into streaming apps.
- **Minute-aligned clocks & event-driven app cache:** Clocks wake once per minute instead of every second, and installed apps refresh strictly via `PackageChangeReceiver` rather than rescanning `PackageManager` on every Home press.

---

## Building Locally

Requires **JDK 17** and the **Android SDK** (`compileSdk 36`).

```bash
# Run unit tests (41 unit tests)
./gradlew testDebugUnitTest testReleaseUnitTest

# Build debug APK
./gradlew assembleDebug

# Build R8-minified release APK + lint check
./gradlew lintRelease assembleRelease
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

- If using the built-in Accessibility Home & Sleep Handler, simply turn it off in **Android TV Settings → Accessibility**.
- To restore another installed launcher via ADB:
  ```bash
  adb shell cmd package set-home-activity <other.launcher.pkg>/.MainActivity
  ```

### TV Cleanup & Automated Setup Script (`tools/`)

Want to safely clean up bloatware, optimize a slow Android TV (Android 7–16), and install/configure Aura TV from a phone (Termux / AI agent / LADB), macOS, Linux, or Windows PowerShell? See **[tools/README.md](tools/README.md)** for [`tools/aura-tv-tuneup.sh`](tools/aura-tv-tuneup.sh) and [`tools/aura-tv-tuneup.ps1`](tools/aura-tv-tuneup.ps1) (read-only `--scan`/`--json`, reversible `pm disable-user`, live HDMI/remote/streaming brick guards, automatic rollback scripts, and all-in-one `--prep-aura`).

---

## Changelog

See [CHANGELOG.md](CHANGELOG.md) for the full release history (`v1.1.2` → `v1.2.7`).

## License

Copyright (c) 2026 gcoayla. Released under the [GNU General Public License v3.0](LICENSE) — free to use, study, modify, and share; any distributed modifications must remain open source under GPLv3.
