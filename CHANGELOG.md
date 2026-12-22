# Changelog

All notable changes to **Aura TV Launcher** are documented in this file.

## [1.2.7] - 2026-12-22

### Added
- **Automatic IP Geolocation Weather:** Zero-permission HTTPS IP lookup (`get.geojs.io` primary with `ipwho.is` fallback) automatically resolves the local city for Open-Meteo weather on fresh installs or when set to Auto.
- **Persistent Manual Override & Quick Toggle:** Added an **Auto (IP)** toggle pill in **Customize → Header** alongside D-pad city search, keeping manual city overrides intact across restarts.
- Unit test coverage for geolocation JSON parsing and weather formatting (`WeatherFormattingTest`).

### Maintenance
- Resolved Android Lint warnings (`ObsoleteSdkInt`, `ModifierParameter`, `SdCardPath`, `UnspecifiedRegisterReceiverFlag`, `ApplySharedPref`), removed dead code (`clearWeatherCity`) and 3 unused string resources (`clear`, `on`, `loading_apps`) across English and Spanish locales, and added JVM crash log patterns to `.gitignore`.

## [1.2.6] - 2026-12-19

### Added
- **Instant Return-to-Home Cache:** Eliminated the loading spinner after Android's `lowmemorykiller` reclaims the launcher on low-RAM TVs via a frame-0 config snapshot mirror, a compact `app_index_v1.json` catalog, and a `cacheDir/art_cache_v1` micro-WebP artwork cache with priority top-row hydration.
- **Smooth Artwork Fade-In & First-Install Skeletons:** Added a subtle 140 ms tile banner fade-in without placeholder Apps-icon flicker, plus frosted glass skeleton shelves (`LauncherSkeletonContent`) for true first-ever launches.

## [1.2.5] - 2026-12-19

### Changed
- **Frosted Pearl Spark Pinned Badge:** Redesigned the pinned-favorites tile indicator with a custom 4-point `PearlSparkGlyph` vector that adapts cleanly to the active theme on focus, stays hidden inside the dedicated Favorites shelf and Minimal Dock to prevent clutter, and aligns with the Hero Spotlight `PINNED` tag and Quick Action pin row.

## [1.2.4] - 2026-12-19

### Fixed
- **Hold-OK Carryover Click Guard:** Added `TvSelectKeyTracker` so releasing the remote OK/Enter key immediately after opening `AppActionDialog` no longer triggers an accidental launch of the app underneath.

## [1.2.3] - 2026-12-18

### Fixed & Hardened
- Full adversarial QA hardening pass verified across 9 end-to-end Android TV emulator scenarios:
  - Config & JSON backup sanitization, corrupted DataStore self-recovery, and Safe Recovery Mode shelf isolation.
  - Strict Watch Next intent validation and package pinning to prevent unsafe deep links.
  - Accessibility service hardening and crash-loop protection, plus safer `NowPlayingListenerService` and `AppRepository` error handling.
  - Fixed `AppActionDialog` 1080p scrolling and Back handling, `AppAppearanceDialog` D-pad keyboard (`3–9`, Space, Clear), Compact Grid phantom reordering, `AllAppsOverlay`/`SearchOverlay` Menu key & modal focus restoration, and `CustomizeDrawer` scrolled-tab sub-dialog focus return.

## [1.2.2] - 2026-12-18

### Fixed & Changed
- Fixed header-to-shelves `DPAD_DOWN` focus trap and hardened TV focus restoration across layouts.
- Polished the centered Now Playing bar with a translucent glassmorphic finish.
- Updated repository screenshots, animated GIF previews, and verified hardware performance benchmarks.
- Switched open-source license to **GNU GPLv3**.

## [1.2.1] - 2026-12-16

### Added
- Dedicated centered **Now Playing** header bar with album artwork, direct launch into the playing media app, and inline **Previous / Play-Pause / Next** D-pad controls.

## [1.2.0] - 2026-12-16

### Added
- **Auto Time-of-Day Themes:** Automatic Day / Evening / Late Night theme transitions across 6 dark themes, customizable per slot.
- **Sleep Timer:** 1-tap `15m–90m` countdown with `+15m` extend, header countdown badge, 60-second warning toast, and Ambient Mode or TV Power Off actions.
- **Custom Remote Shortcuts:** Remappable color, channel, info, star, and menu keys for launcher actions or direct app launches.
- Foreground-gated background polling and minute-aligned clock updates.

## [1.1.2] - 2026-12-16

### Added
- Initial public release of **Aura TV Launcher** with Cinematic, Minimal Dock, and Compact Grid layouts, Open-Meteo weather, local custom wallpapers/banners/icons, Watch Next integration, portable JSON backups, and bilingual English/Spanish support.
