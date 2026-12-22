# Aura TV Tune-Up (`aura-tv-tuneup`)

Standalone, zero-dependency, cross-version Android TV cleanup and **Aura TV Launcher** preparation tool.

Works across **Android TV 7.0 through 16 (API 24–36+)** and major OEMs (**Xiaomi / PatchWall, TCL, Sony Bravia, Hisense, Philips, NVIDIA Shield, Chromecast / Onn / generic boxes**), and runs from:
- **Android phones** (Termux + `android-tools`, phone AI agents, or wireless ADB apps like LADB / Bugjaeger)
- **Windows** (`tools/aura-tv-tuneup.ps1` native PowerShell 5.1/7+ wrapper, or Git Bash / WSL)
- **macOS & Linux** (`tools/aura-tv-tuneup.sh`)
- **Directly inside `adb shell`** on any TV (uses only `/system/bin/sh` + universal `toybox` utilities—no `awk`, `jq`, or `python`)

---

## Safety Guarantees (Zero-Brick Design)

1. **Read-only by default (`--scan`):** Never modifies anything until you explicitly run `--apply`, `--prep-aura`, `--disable`, `--enable`, or `--restore`.
2. **100% Reversible on Every Android Version:** Always uses `pm disable-user --user 0` (never `pm uninstall --user 0` on system packages), so even **Android 7 & 8** (which lack `cmd package install-existing`) can undo every package with `pm enable`.
3. **Live 3-Layer Brick Guard:**
   - **Dynamic hardware & OS discovery on the live TV:** Automatically protects the active Home launcher, **every `TvInputService` provider** (HDMI 1–4, CEC, AV, Composite, Live Tuner), active keyboards/voice IMEs, active WebView, active Accessibility services (e.g., TalkBack if turned on), and active Screensaver (Google Backdrop).
   - **Hard-protected core & hardware blocklist:** Never touches Android framework, Settings, SystemUI, Google Play/GMS/GSF, Chromecast (`mediashell`), Bluetooth remote services, Miracast, Widevine/DRM, or SoC TV daemons (`mediatek`, `amlogic`, `realtek`, `mstar`, `mitv.service`, etc.).
   - **Streaming apps untouched by default:** Netflix, YouTube, Prime Video, Disney+, Max, Apple TV, Spotify, Plex, Jellyfin, Kodi, VLC, Twitch, Kick, Crunchyroll, Stremio, etc. are explicitly protected.
   - **TV sanity check:** Refuses to mutate non-TV devices (like your Android phone in Termux) unless `--allow-non-tv` is passed.
4. **Stock Launcher Kept Enabled by Default:** Neither `--apply` nor `--prep-aura` disables your stock TV launcher unless you explicitly pass `--disable-stock-launcher`, which itself refuses to run unless an alternate Home launcher (e.g. `com.auratv.launcher`) is verified installed, enabled, and advertising a `CATEGORY_HOME` activity.
5. **Automatic Rollback Script Before Any Change:** Every mutating run saves a standalone `restore.sh` script on the TV (`/data/local/tmp/aura-tuneup-backups/`) and automatically pulls a copy into `./tv-backups/` on your phone or PC.

---

## Quick Start

### 1. From an Android Phone (Termux or Phone AI Agent)

Install ADB once in Termux:
```sh
pkg update && pkg install android-tools
```

Run a read-only scan (use `--json` for structured agent output):
```sh
./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --scan
./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --scan --json
```

Preview exact changes (dry-run):
```sh
./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --plan --profile safe
```

Clean up the TV while **leaving the stock launcher enabled**:
```sh
./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --apply --profile safe
```

**All-in-one Aura TV Prep** (safe cleanup + install APK + ART `speed-profile` compile + standby whitelist + Now Playing grant + non-destructive Home setup, stock launcher still enabled):
```sh
./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --prep-aura app-release.apk
```

Same all-in-one prep, also **disabling the stock launcher** after verifying Aura TV is installed & ready:
```sh
./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --prep-aura app-release.apk --disable-stock-launcher
```

Undo everything at any time:
```sh
./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --restore ./tv-backups/restore-<device>-<timestamp>.sh
```

---

### 2. From Windows PowerShell (Native Wrapper)

```powershell
# Read-only scan (human or JSON)
.\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action scan
.\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action scan -Json

# Preview changes without modifying the TV
.\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action plan -Profile safe

# Clean up TV (keeps stock launcher & streaming apps untouched)
.\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action apply -Profile safe

# All-in-one Aura TV prep (cleanup + APK install + compile + whitelist + Now Playing)
.\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action prep-aura -ApkPath .\app\build\outputs\apk\release\app-release.apk

# Optional: also disable stock launcher after verifying Aura TV is ready
.\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action prep-aura -ApkPath .\app\build\outputs\apk\release\app-release.apk -DisableStockLauncher

# Undo everything from pulled rollback script
.\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action restore -RestorePath .\tv-backups\restore-<device>-<timestamp>.sh
```

---

### 3. Directly Inside Phone ADB Apps (LADB / Bugjaeger / aShell)

Push `aura-tv-tuneup.sh` once to `/data/local/tmp/aura-tv-tuneup.sh`, then run inside `adb shell`:
```sh
sh /data/local/tmp/aura-tv-tuneup.sh --scan
sh /data/local/tmp/aura-tv-tuneup.sh --apply --profile safe
sh /data/local/tmp/aura-tv-tuneup.sh --list-backups
```

---

## Profiles & Version-Aware Optimizations

| Profile | What It Does |
| :--- | :--- |
| `safe` *(default)* | Disables only verified zero-risk telemetry, print spoolers, legacy AOSP screensavers (keeps Google Backdrop), discontinued Play Music, Android 12+ AdServices/Personalization/HealthConnect, and verified OEM ad/demo bloat (Xiaomi PatchWall/analytics, TCL/Sony/Hisense/Philips retail & telemetry). Sets snappy `0.5x` animation scales, disables ANR error popups, trims app caches + best-effort `sm fstrim`, and whitelists Aura TV from standby throttling. |
| `debloat` | Everything in `safe`, plus heavier optional cuts for 1–2 GB RAM TVs (`com.google.android.tvrecommendations` — note: also disables Watch Next — `play.games`, `talkback` only if disabled, unused AOSP Calendar/Contacts, NVIDIA TegraZone). |

### AI Agent Workflow (`--scan --json` + Guarded `--disable`)

1. Run `--scan --json` and inspect `device`, `top_ram_processes`, `safe_candidates`, `debloat_candidates`, and `unknown_oem_packages`.
2. Run `--apply --profile safe` (or `--prep-aura`).
3. If an unfamiliar TV brand exposes an unknown vendor ad/telemetry package in `unknown_oem_packages`, you can disable it individually with `--disable <package>` — it still runs through the full 3-layer brick guard and writes to the rollback script.
