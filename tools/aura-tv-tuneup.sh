#!/usr/bin/env sh
# ==============================================================================
# Aura TV Tune-Up — Universal, Zero-Brick Android TV Cleanup & Launcher Prep
# ==============================================================================
# Dual-mode pure POSIX sh / Android mksh script:
#   - Host mode (Android phone Termux, phone AI agents, macOS, Linux, Git Bash):
#       Connects via ADB, pushes itself once to /data/local/tmp, runs in a single
#       fast on-device session, and pulls rollback snapshots back to ./tv-backups/.
#   - On-device mode (adb shell, LADB, Bugjaeger, PowerShell wrapper):
#       Runs natively on Android TV 7.0 through 16 (API 24-36+) using only
#       universal /system/bin/sh (mksh) + toybox utilities (no awk, jq, python).
#
# Safety guarantees:
#   1. Read-only --scan by default; never modifies anything without --apply,
#      --prep-aura, --disable, --enable, or --restore.
#   2. Always uses reversible `pm disable-user --user 0` (never `pm uninstall`
#      on system packages), so Android 7 & 8 remain 100% undoable with `pm enable`.
#   3. Live 3-layer brick guard protects active Home launcher, all TvInputService
#      (HDMI/Tuner/AV) providers, active IME/WebView/Accessibility/Screensaver,
#      core OS/Google/remote/Cast/Miracast daemons, and all streaming apps.
#   4. Stock launcher stays enabled by default; `--disable-stock-launcher` only
#      proceeds after verifying an alternate Home launcher is installed & enabled.
#   5. Generates a timestamped standalone rollback script BEFORE any mutation,
#      ordered cleanly: (1) pm enable -> (2) settings/listeners -> (3) default Home.
# ==============================================================================

set -u

SCRIPT_VERSION="1.0.0"
AURA_PKG="com.auratv.launcher"
AURA_HOME_COMPONENT="com.auratv.launcher/.MainActivity"
AURA_NOTIF_LISTENER="com.auratv.launcher/com.auratv.launcher.media.NowPlayingListenerService"
REMOTE_SCRIPT_PATH="/data/local/tmp/aura-tv-tuneup.sh"
REMOTE_BACKUP_ROOT="/data/local/tmp/aura-tuneup-backups"

# CLI state
MODE="scan"
PROFILE="safe"
OUTPUT_JSON=0
ON_DEVICE=0
ALLOW_NON_TV=0
DISABLE_STOCK_LAUNCHER=0
KEEP_ANIMATIONS=0
SKIP_CACHE_TRIM=0
ANIM_SCALE="0.5"
TARGET=""
APK_PATH=""
ALT_LAUNCHER="$AURA_PKG"
RESTORE_PATH=""
SINGLE_PKG=""
BACKUP_DIR_HOST="./tv-backups"
KEEP_PKGS=""

usage() {
    cat <<'EOF'
Aura TV Tune-Up v1.0.0 — Safe, cross-version Android TV cleanup & Aura TV prep

USAGE:
  Host mode (Termux, phone agent, macOS, Linux, Git Bash):
    ./tools/aura-tv-tuneup.sh [--target <ip[:port]|serial>] [ACTION] [OPTIONS]

  Direct on-device mode (adb shell / LADB / Bugjaeger):
    sh /data/local/tmp/aura-tv-tuneup.sh [ACTION] [OPTIONS]

ACTIONS (default: --scan):
  --scan                   Read-only audit: device info, RAM hogs, bloat, safety report
  --plan                   Dry-run preview of every change for the chosen profile
  --apply                  Apply cleanup for --profile (leaves stock launcher enabled)
  --prep-aura [apk_path]   All-in-one: safe cleanup + optional APK install + ART compile
                           + standby whitelist + Now Playing grant + Home setup
  --restore <path>         Restore packages & settings from a saved rollback script
  --disable <package>      Safely disable one package (enforces full 3-layer brick guard)
  --enable <package>       Re-enable a previously disabled package
  --list-backups           List rollback snapshots stored on the TV
  -h, --help               Show this help message

OPTIONS:
  --target <ip[:port]>     ADB target (e.g. 192.168.1.50:5555 or emulator-5554)
  --profile <safe|debloat> Cleanup tier (default: safe; streaming apps always untouched)
  --json                   Emit strictly valid JSON output (ideal for AI agents)
  --disable-stock-launcher Opt-in: disable stock TV launcher ONLY after verifying an
                           alternate Home launcher is installed and enabled
  --keep-stock-launcher    Explicitly keep the stock TV launcher enabled (default)
  --alt-launcher <pkg>     Alternate launcher package to verify (default: com.auratv.launcher)
  --keep <pkg>             Extra package to protect (repeatable)
  --anim-scale <val>       Animation scale for --apply/--prep-aura (default: 0.5)
  --keep-animations        Do not modify animation scales
  --skip-cache-trim        Skip pm trim-caches / sm fstrim
  --backup-dir <dir>       Local folder for pulled backups in host mode (default: ./tv-backups)
  --allow-non-tv           Allow mutating a device without android.software.leanback
  --on-device              Force on-device execution mode (used internally by host mode)
  --version                Print script version

EXAMPLES:
  # 1. Read-only scan (human-readable or JSON for a phone agent)
  ./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --scan
  ./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --scan --json

  # 2. Preview safe cleanup without changing anything
  ./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --plan --profile safe

  # 3. Clean up a TV while keeping its stock launcher intact
  ./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --apply --profile safe

  # 4. Full cleanup + install & configure Aura TV (stock launcher kept enabled)
  ./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --prep-aura app/build/outputs/apk/release/app-release.apk

  # 5. Full cleanup + Aura TV + disable stock launcher (verified safe)
  ./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --prep-aura app-release.apk --disable-stock-launcher

  # 6. Undo everything from a saved rollback script
  ./tools/aura-tv-tuneup.sh --target 192.168.1.50:5555 --restore ./tv-backups/restore-MiTV-MOOQ2-20261222-120000.sh
EOF
}

json_escape() {
    printf '%s' "$1" | tr '\r\n\t' '   ' | sed 's/\\/\\\\/g; s/"/\\"/g'
}

die() {
    if [ "$OUTPUT_JSON" -eq 1 ]; then
        printf '{"tool":"aura-tv-tuneup","version":"%s","mode":"%s","status":"error","error":"%s"}\n' \
            "$SCRIPT_VERSION" "$MODE" "$(json_escape "$1")"
    else
        printf 'ERROR: %s\n' "$1" >&2
    fi
    exit 1
}

warn() {
    if [ "$OUTPUT_JSON" -eq 0 ]; then
        printf 'WARN: %s\n' "$1" >&2
    fi
}

info() {
    if [ "$OUTPUT_JSON" -eq 0 ]; then
        printf '%s\n' "$1"
    fi
}

# Validate Android package names strictly (prevents shell/flag injection)
is_valid_pkg_name() {
    case "$1" in
        ""|-*|*[!a-zA-Z0-9._]*) return 1 ;;
        *.*) return 0 ;;
        android) return 0 ;;
        *) return 1 ;;
    esac
}

is_valid_anim_scale() {
    case "$1" in
        0|0.0|0.25|0.5|0.75|1|1.0|1.5|2|2.0) return 0 ;;
        *) return 1 ;;
    esac
}

# ------------------------------------------------------------------------------
# Argument Parsing
# ------------------------------------------------------------------------------
parse_args() {
    while [ $# -gt 0 ]; do
        case "$1" in
            --scan)
                MODE="scan"
                ;;
            --plan|--dry-run)
                MODE="plan"
                ;;
            --apply)
                MODE="apply"
                ;;
            --prep-aura)
                MODE="prep-aura"
                if [ $# -ge 2 ]; then
                    case "$2" in
                        -*) ;;
                        *) APK_PATH="$2"; shift ;;
                    esac
                fi
                ;;
            --restore)
                MODE="restore"
                [ $# -ge 2 ] || die "--restore requires a backup/restore file path"
                RESTORE_PATH="$2"
                shift
                ;;
            --disable)
                MODE="disable"
                [ $# -ge 2 ] || die "--disable requires a package name"
                SINGLE_PKG="$2"
                shift
                ;;
            --enable)
                MODE="enable"
                [ $# -ge 2 ] || die "--enable requires a package name"
                SINGLE_PKG="$2"
                shift
                ;;
            --list-backups)
                MODE="list-backups"
                ;;
            --target|-s)
                [ $# -ge 2 ] || die "$1 requires an ADB target (e.g. 192.168.1.50:5555)"
                TARGET="$2"
                shift
                ;;
            --profile)
                [ $# -ge 2 ] || die "--profile requires safe or debloat"
                PROFILE="$2"
                shift
                ;;
            --json)
                OUTPUT_JSON=1
                ;;
            --disable-stock-launcher)
                DISABLE_STOCK_LAUNCHER=1
                ;;
            --keep-stock-launcher)
                DISABLE_STOCK_LAUNCHER=0
                ;;
            --alt-launcher)
                [ $# -ge 2 ] || die "--alt-launcher requires a package name"
                ALT_LAUNCHER="$2"
                shift
                ;;
            --keep)
                [ $# -ge 2 ] || die "--keep requires a package name"
                is_valid_pkg_name "$2" || die "Invalid package name for --keep: $2"
                KEEP_PKGS="${KEEP_PKGS} $2"
                shift
                ;;
            --anim-scale)
                [ $# -ge 2 ] || die "--anim-scale requires a value (e.g. 0.5 or 1.0)"
                is_valid_anim_scale "$2" || die "Unsupported --anim-scale '$2' (allowed: 0, 0.25, 0.5, 0.75, 1.0, 1.5, 2.0)"
                ANIM_SCALE="$2"
                shift
                ;;
            --keep-animations)
                KEEP_ANIMATIONS=1
                ;;
            --skip-cache-trim)
                SKIP_CACHE_TRIM=1
                ;;
            --backup-dir)
                [ $# -ge 2 ] || die "--backup-dir requires a directory path"
                BACKUP_DIR_HOST="$2"
                shift
                ;;
            --allow-non-tv)
                ALLOW_NON_TV=1
                ;;
            --on-device)
                ON_DEVICE=1
                ;;
            --version)
                printf 'aura-tv-tuneup %s\n' "$SCRIPT_VERSION"
                exit 0
                ;;
            -h|--help)
                usage
                exit 0
                ;;
            *)
                die "Unknown argument: $1 (run with --help)"
                ;;
        esac
        shift
    done

    case "$PROFILE" in
        safe|debloat) ;;
        *) die "Invalid --profile '$PROFILE' (expected: safe or debloat)" ;;
    esac

    is_valid_pkg_name "$ALT_LAUNCHER" || die "Invalid --alt-launcher package: $ALT_LAUNCHER"

    if [ "$MODE" = "disable" ] || [ "$MODE" = "enable" ]; then
        is_valid_pkg_name "$SINGLE_PKG" || die "Invalid package name: $SINGLE_PKG"
    fi
}

# ------------------------------------------------------------------------------
# Execution Mode Detection (Never mistake a Termux Android phone for the TV!)
# ------------------------------------------------------------------------------
detect_execution_mode() {
    if [ "$ON_DEVICE" -eq 1 ]; then
        case "${PREFIX:-}" in
            *com.termux*)
                die "Refusing --on-device inside Termux on a phone. Pass --target <TV_IP>:5555 to run over ADB."
                ;;
        esac
        return 0
    fi

    if [ -n "$TARGET" ]; then
        ON_DEVICE=0
        return 0
    fi

    if [ -n "${TERMUX_VERSION:-}" ]; then
        ON_DEVICE=0
        return 0
    fi
    case "${PREFIX:-}" in
        *com.termux*)
            ON_DEVICE=0
            return 0
            ;;
    esac

    uid="$(id -u 2>/dev/null || echo "")"
    if [ -x /system/bin/pm ] && [ -x /system/bin/getprop ]; then
        if [ "$uid" = "2000" ] || [ "$uid" = "0" ]; then
            ON_DEVICE=1
            return 0
        fi
    fi

    ON_DEVICE=0
}

# ==============================================================================
# HOST MODE (Termux / Phone Agent / macOS / Linux / Git Bash)
# ==============================================================================
run_host_mode() {
    command -v adb >/dev/null 2>&1 || die "'adb' not found in PATH. Install Android platform-tools (Termux: pkg install android-tools)."

    # Auto-connect when TARGET looks like host:port or IPv4
    if [ -n "$TARGET" ]; then
        case "$TARGET" in
            *:[0-9]*)
                adb connect "$TARGET" >/dev/null 2>&1 || true
                ;;
            [0-9]*.[0-9]*.[0-9]*.[0-9]*)
                TARGET="${TARGET}:5555"
                adb connect "$TARGET" >/dev/null 2>&1 || true
                ;;
        esac
    else
        dev_list="$(adb devices 2>/dev/null | sed '1d' | grep '[[:space:]]device$' | cut -f1 | tr -d '\r')"
        dev_count="$(printf '%s\n' "$dev_list" | grep -c '.' || true)"
        if [ "$dev_count" -eq 0 ]; then
            die "No connected ADB devices. Connect first or pass --target <TV_IP>:5555."
        elif [ "$dev_count" -gt 1 ]; then
            if [ "$OUTPUT_JSON" -eq 0 ]; then
                printf 'Multiple ADB devices connected:\n%s\n' "$dev_list" >&2
            fi
            die "Multiple ADB devices connected. Pass --target <serial|ip:port> to pick one."
        fi
        TARGET="$dev_list"
    fi

    dev_state="$(adb -s "$TARGET" get-state 2>/dev/null | tr -d '\r' || true)"
    if [ "$dev_state" != "device" ]; then
        die "ADB target '$TARGET' is not ready (state: '${dev_state:-offline}'). Check Wireless/USB Debugging and accept the RSA prompt on your TV."
    fi

    # Handle --prep-aura local APK install before on-device prep
    if [ "$MODE" = "prep-aura" ] && [ -n "$APK_PATH" ]; then
        [ -f "$APK_PATH" ] || die "APK file not found: $APK_PATH"
        info "[host] Installing Aura TV APK onto $TARGET: $APK_PATH"
        if [ "$OUTPUT_JSON" -eq 1 ]; then
            adb -s "$TARGET" install -r "$APK_PATH" >/dev/null 2>&1 || die "Failed to install APK: $APK_PATH"
        else
            adb -s "$TARGET" install -r "$APK_PATH" >&2 || die "Failed to install APK: $APK_PATH"
        fi
    fi

    # Handle local restore file push if user passed a host-side path
    remote_restore_arg=""
    if [ "$MODE" = "restore" ]; then
        if [ -f "$RESTORE_PATH" ]; then
            remote_restore_arg="/data/local/tmp/aura-restore-input.sh"
            info "[host] Pushing local restore script to TV..."
            adb -s "$TARGET" push "$RESTORE_PATH" "$remote_restore_arg" >/dev/null 2>&1 || die "Failed to push restore script"
            adb -s "$TARGET" shell "tr -d '\r' < '$remote_restore_arg' > '${remote_restore_arg}.lf' && mv '${remote_restore_arg}.lf' '$remote_restore_arg'" >/dev/null 2>&1 || true
        else
            remote_restore_arg="$RESTORE_PATH"
        fi
    fi

    # Push this script itself (ensuring LF line endings)
    self_path="$0"
    if [ ! -f "$self_path" ]; then
        self_path="$(command -v "$0" 2>/dev/null || echo "$0")"
    fi
    [ -f "$self_path" ] || die "Cannot locate script file at '$self_path'"
    adb -s "$TARGET" push "$self_path" "$REMOTE_SCRIPT_PATH" >/dev/null 2>&1 || die "Failed to push script to $REMOTE_SCRIPT_PATH"
    adb -s "$TARGET" shell "tr -d '\r' < '$REMOTE_SCRIPT_PATH' > '${REMOTE_SCRIPT_PATH}.lf' && mv '${REMOTE_SCRIPT_PATH}.lf' '$REMOTE_SCRIPT_PATH'" >/dev/null 2>&1 || true

    # Build sanitized remote command string
    safe_restore="$(printf '%s' "$remote_restore_arg" | sed "s/'/'\\\\''/g")"
    remote_cmd="sh '$REMOTE_SCRIPT_PATH' --on-device"
    case "$MODE" in
        scan) remote_cmd="$remote_cmd --scan" ;;
        plan) remote_cmd="$remote_cmd --plan" ;;
        apply) remote_cmd="$remote_cmd --apply" ;;
        prep-aura) remote_cmd="$remote_cmd --prep-aura" ;;
        list-backups) remote_cmd="$remote_cmd --list-backups" ;;
        disable) remote_cmd="$remote_cmd --disable '$SINGLE_PKG'" ;;
        enable) remote_cmd="$remote_cmd --enable '$SINGLE_PKG'" ;;
        restore) remote_cmd="$remote_cmd --restore '$safe_restore'" ;;
    esac

    remote_cmd="$remote_cmd --profile '$PROFILE' --alt-launcher '$ALT_LAUNCHER' --anim-scale '$ANIM_SCALE'"
    [ "$OUTPUT_JSON" -eq 1 ] && remote_cmd="$remote_cmd --json"
    [ "$DISABLE_STOCK_LAUNCHER" -eq 1 ] && remote_cmd="$remote_cmd --disable-stock-launcher"
    [ "$KEEP_ANIMATIONS" -eq 1 ] && remote_cmd="$remote_cmd --keep-animations"
    [ "$SKIP_CACHE_TRIM" -eq 1 ] && remote_cmd="$remote_cmd --skip-cache-trim"
    [ "$ALLOW_NON_TV" -eq 1 ] && remote_cmd="$remote_cmd --allow-non-tv"
    for kpkg in $KEEP_PKGS; do
        remote_cmd="$remote_cmd --keep '$kpkg'"
    done

    # Execute in a single fast on-device session
    adb -s "$TARGET" shell "$remote_cmd"
    rc=$?

    # Pull latest rollback script locally after any mutating run
    if [ "$rc" -eq 0 ]; then
        case "$MODE" in
            apply|prep-aura|disable)
                latest_backup="$(adb -s "$TARGET" shell "cat '$REMOTE_BACKUP_ROOT/LATEST' 2>/dev/null" | tr -d '\r' || true)"
                if [ -n "$latest_backup" ]; then
                    mkdir -p "$BACKUP_DIR_HOST" 2>/dev/null || true
                    safe_tag="$(basename "$latest_backup" | tr -c 'a-zA-Z0-9._-' '_')"
                    local_restore="$BACKUP_DIR_HOST/restore-${safe_tag}.sh"
                    if adb -s "$TARGET" pull "$latest_backup/restore.sh" "$local_restore" >/dev/null 2>&1; then
                        chmod +x "$local_restore" 2>/dev/null || true
                        if [ "$OUTPUT_JSON" -eq 0 ]; then
                            printf '\n[host] Pulled rollback script: %s\n' "$local_restore"
                            printf '[host] Undo anytime: %s --target %s --restore %s\n' "$0" "$TARGET" "$local_restore"
                        fi
                    fi
                fi
                ;;
        esac
    fi

    if [ -n "$remote_restore_arg" ] && [ "$remote_restore_arg" = "/data/local/tmp/aura-restore-input.sh" ]; then
        adb -s "$TARGET" shell "rm -f '$remote_restore_arg'" >/dev/null 2>&1 || true
    fi

    exit "$rc"
}

# ==============================================================================
# ON-DEVICE ENGINE (Android TV 7.0 -> 16 / API 24-36+)
# ==============================================================================

WORKDIR=""
NL='
'
cleanup_workdir() {
    if [ -n "$WORKDIR" ] && [ -d "$WORKDIR" ]; then
        rm -rf "$WORKDIR" 2>/dev/null || true
    fi
}

load_nl_set() {
    # Load newline-delimited file into a single shell variable bounded by $NL
    # for zero-fork O(1)-fork membership checks in mksh/POSIX sh.
    if [ -s "$1" ]; then
        printf '%s%s%s' "$NL" "$(cat "$1")" "$NL"
    else
        printf '%s' "$NL"
    fi
}

nl_contains() {
    # $1 = newline-bounded set variable, $2 = exact item
    case "$1" in
        *"${NL}${2}${NL}"*) return 0 ;;
        *) return 1 ;;
    esac
}

list_contains() {
    [ -f "$1" ] || return 1
    grep -Fxq "$2" "$1" 2>/dev/null
}

append_unique() {
    [ -n "$2" ] || return 0
    if ! grep -Fxq "$2" "$1" 2>/dev/null; then
        printf '%s\n' "$2" >> "$1"
    fi
}

collect_device_facts() {
    DEV_MANUFACTURER="$(getprop ro.product.manufacturer 2>/dev/null | tr -d '\r')"
    DEV_BRAND="$(getprop ro.product.brand 2>/dev/null | tr -d '\r')"
    DEV_MODEL="$(getprop ro.product.model 2>/dev/null | tr -d '\r')"
    DEV_DEVICE="$(getprop ro.product.device 2>/dev/null | tr -d '\r')"
    DEV_RELEASE="$(getprop ro.build.version.release 2>/dev/null | tr -d '\r')"
    DEV_SDK="$(getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')"
    DEV_ABI="$(getprop ro.product.cpu.abi 2>/dev/null | tr -d '\r')"

    case "$DEV_SDK" in
        ''|*[!0-9]*) DEV_SDK=24 ;;
    esac

    oem_lc="$(printf '%s %s %s' "$DEV_MANUFACTURER" "$DEV_BRAND" "$DEV_MODEL" | tr 'A-Z' 'a-z')"
    case "$oem_lc" in
        *xiaomi*|*redmi*|*mitv*|*mibox*) OEM_PROFILE="xiaomi" ;;
        *tcl*|*thomson*|*iffalcon*|*ffalcon*) OEM_PROFILE="tcl" ;;
        *sony*|*bravia*) OEM_PROFILE="sony" ;;
        *hisense*|*vidaa*) OEM_PROFILE="hisense" ;;
        *philips*|*tpv*) OEM_PROFILE="philips" ;;
        *nvidia*|*shield*) OEM_PROFILE="nvidia" ;;
        *amazon*|*aft*) OEM_PROFILE="amazon" ;;
        *) OEM_PROFILE="generic" ;;
    esac

    IS_TV=0
    if pm list features 2>/dev/null | tr -d '\r' | grep -qE 'android\.software\.leanback|android\.hardware\.type\.television'; then
        IS_TV=1
    fi

    # RAM (MB) from /proc/meminfo
    ram_total_kb="$(grep '^MemTotal:' /proc/meminfo 2>/dev/null | sed 's/[^0-9]//g' | head -n 1)"
    ram_avail_kb="$(grep '^MemAvailable:' /proc/meminfo 2>/dev/null | sed 's/[^0-9]//g' | head -n 1)"
    if [ -z "$ram_avail_kb" ]; then
        ram_avail_kb="$(grep '^MemFree:' /proc/meminfo 2>/dev/null | sed 's/[^0-9]//g' | head -n 1)"
    fi
    RAM_TOTAL_MB=$(( ${ram_total_kb:-0} / 1024 ))
    RAM_AVAIL_MB=$(( ${ram_avail_kb:-0} / 1024 ))

    # Storage (/data) in MB from df -k (handles wrapped 2-line df output cleanly)
    df_line="$(df -P -k /data 2>/dev/null | tail -n 1 | tr -d '\r')"
    if [ -z "$df_line" ]; then
        df_line="$(df -k /data 2>/dev/null | tail -n 1 | tr -d '\r')"
    fi
    df_norm="$(printf '%s' "$df_line" | sed 's/^[[:space:]]*//' | tr -s ' ')"
    f1="$(printf '%s' "$df_norm" | cut -d' ' -f1)"
    case "$f1" in
        ''|*[!0-9]*)
            st_total_kb="$(printf '%s' "$df_norm" | cut -d' ' -f2)"
            st_avail_kb="$(printf '%s' "$df_norm" | cut -d' ' -f4)"
            ;;
        *)
            st_total_kb="$f1"
            st_avail_kb="$(printf '%s' "$df_norm" | cut -d' ' -f3)"
            ;;
    esac
    case "$st_total_kb" in ''|*[!0-9]*) st_total_kb=0 ;; esac
    case "$st_avail_kb" in ''|*[!0-9]*) st_avail_kb=0 ;; esac
    STORAGE_TOTAL_MB=$(( st_total_kb / 1024 ))
    STORAGE_AVAIL_MB=$(( st_avail_kb / 1024 ))

    # Current animation scales & telemetry setting
    ANIM_W="$(settings get global window_animation_scale 2>/dev/null | tr -d '\r')"
    ANIM_T="$(settings get global transition_animation_scale 2>/dev/null | tr -d '\r')"
    ANIM_D="$(settings get global animator_duration_scale 2>/dev/null | tr -d '\r')"
    TELEM_ERR="$(settings get global send_action_app_error 2>/dev/null | tr -d '\r')"

    # Package inventories (plus in-memory sets for zero-fork lookups)
    pm list packages -e 2>/dev/null | tr -d '\r' | sed 's/^package://' | sort > "$WORKDIR/pkgs_enabled.txt"
    pm list packages -d 2>/dev/null | tr -d '\r' | sed 's/^package://' | sort > "$WORKDIR/pkgs_disabled.txt"
    pm list packages -s 2>/dev/null | tr -d '\r' | sed 's/^package://' | sort > "$WORKDIR/pkgs_system.txt"
    pm list packages -3 2>/dev/null | tr -d '\r' | sed 's/^package://' | sort > "$WORKDIR/pkgs_thirdparty.txt"
    PKGS_ENABLED_SET="$(load_nl_set "$WORKDIR/pkgs_enabled.txt")"
    PKGS_DISABLED_SET="$(load_nl_set "$WORKDIR/pkgs_disabled.txt")"
    PKGS_SYSTEM_SET="$(load_nl_set "$WORKDIR/pkgs_system.txt")"

    # Active default Home launcher
    DEFAULT_HOME_COMP="$(cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null | tr -d '\r' | tail -n 1)"
    case "$DEFAULT_HOME_COMP" in
        */*) DEFAULT_HOME_PKG="$(printf '%s' "$DEFAULT_HOME_COMP" | cut -d'/' -f1)" ;;
        *)
            DEFAULT_HOME_COMP=""
            DEFAULT_HOME_PKG=""
            ;;
    esac

    # Enumerate installed user-facing Home launchers (API 24-36+)
    : > "$WORKDIR/home_launchers.txt"
    : > "$WORKDIR/home_raw.txt"
    if [ "$DEV_SDK" -ge 28 ]; then
        pm query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null \
            | tr -d '\r' | grep '/' | sed 's/^[[:space:]]*//' | cut -d'/' -f1 | sort -u > "$WORKDIR/home_raw.txt"
    else
        cmd package resolve-activity -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null \
            | tr -d '\r' | grep 'packageName=' | sed 's/.*packageName=//; s/[[:space:]].*//' | sort -u > "$WORKDIR/home_raw.txt"
    fi
    while IFS= read -r hpkg; do
        [ -n "$hpkg" ] || continue
        case "$hpkg" in
            com.android.tv.settings|com.android.settings|com.duokan.factorytest|*factorytest*|*setupwizard*) continue ;;
        esac
        if nl_contains "$PKGS_ENABLED_SET" "$hpkg"; then
            append_unique "$WORKDIR/home_launchers.txt" "$hpkg"
        fi
    done < "$WORKDIR/home_raw.txt"

    # Aura TV status
    AURA_INSTALLED=0
    if nl_contains "$PKGS_ENABLED_SET" "$AURA_PKG"; then
        AURA_INSTALLED=1
        append_unique "$WORKDIR/home_launchers.txt" "$AURA_PKG"
    fi

    NOTIF_LISTENERS="$(settings get secure enabled_notification_listeners 2>/dev/null | tr -d '\r')"
    AURA_NOW_PLAYING=0
    case ":$NOTIF_LISTENERS:" in
        *":$AURA_NOTIF_LISTENER:"*) AURA_NOW_PLAYING=1 ;;
    esac

    # Snapshot live memory PSS per process/package
    : > "$WORKDIR/mem_pss.txt"
    dumpsys meminfo 2>/dev/null | tr -d '\r' | sed -n '/Total PSS by process:/,/^$/p' | grep 'K:' | head -n 25 > "$WORKDIR/mem_raw.txt"
    while IFS= read -r mline; do
        kb_part="$(printf '%s' "$mline" | cut -d':' -f1 | tr -cd '0-9')"
        rest="$(printf '%s' "$mline" | cut -d':' -f2- | sed 's/^[[:space:]]*//')"
        proc_name="$(printf '%s' "$rest" | cut -d' ' -f1)"
        pkg_base="$(printf '%s' "$proc_name" | cut -d':' -f1)"
        case "$kb_part" in ''|*[!0-9]*) kb_part=0 ;; esac
        mb_val=$(( kb_part / 1024 ))
        if [ -n "$proc_name" ]; then
            printf '%s|%s|%s\n' "$mb_val" "$proc_name" "$pkg_base" >> "$WORKDIR/mem_pss.txt"
        fi
    done < "$WORKDIR/mem_raw.txt"
}

get_pkg_ram_mb() {
    total=0
    while IFS='|' read -r mb proc base; do
        if [ "$base" = "$1" ]; then
            total=$(( total + mb ))
        fi
    done < "$WORKDIR/mem_pss.txt"
    printf '%s' "$total"
}

# ------------------------------------------------------------------------------
# Layer 2: Dynamic Runtime Brick Guard (Discovered Live on This TV)
# ------------------------------------------------------------------------------
build_dynamic_protections() {
    : > "$WORKDIR/protected_dynamic.txt"
    : > "$WORKDIR/protected_reasons.txt"

    # 1. Active Home launcher
    if [ -n "$DEFAULT_HOME_PKG" ]; then
        append_unique "$WORKDIR/protected_dynamic.txt" "$DEFAULT_HOME_PKG"
        printf '%s|Active default Home launcher\n' "$DEFAULT_HOME_PKG" >> "$WORKDIR/protected_reasons.txt"
    fi

    # 2. Aura TV, alternate launcher, and user --keep packages
    append_unique "$WORKDIR/protected_dynamic.txt" "$AURA_PKG"
    printf '%s|Aura TV Launcher\n' "$AURA_PKG" >> "$WORKDIR/protected_reasons.txt"
    append_unique "$WORKDIR/protected_dynamic.txt" "$ALT_LAUNCHER"
    for kpkg in $KEEP_PKGS; do
        append_unique "$WORKDIR/protected_dynamic.txt" "$kpkg"
        printf '%s|User --keep protection\n' "$kpkg" >> "$WORKDIR/protected_reasons.txt"
    done

    # 3. Every TvInputService package (HDMI 1-4, Tuner, AV, Composite, CEC)
    dumpsys tv_input 2>/dev/null | tr -d '\r' | grep 'pkg=' \
        | sed 's/.*pkg=//; s/[,} ].*//' | sort -u > "$WORKDIR/tv_inputs_raw.txt"
    if [ "$DEV_SDK" -ge 28 ]; then
        cmd package query-services --brief -a android.media.tv.TvInputService 2>/dev/null \
            | tr -d '\r' | grep '/' | sed 's/^[[:space:]]*//' | cut -d'/' -f1 >> "$WORKDIR/tv_inputs_raw.txt"
    fi
    sort -u "$WORKDIR/tv_inputs_raw.txt" > "$WORKDIR/tv_inputs.txt"
    while IFS= read -r tipkg; do
        is_valid_pkg_name "$tipkg" || continue
        append_unique "$WORKDIR/protected_dynamic.txt" "$tipkg"
        printf '%s|Active TvInputService (HDMI/Tuner/AV)\n' "$tipkg" >> "$WORKDIR/protected_reasons.txt"
    done < "$WORKDIR/tv_inputs.txt"

    # 4. Active Input Methods (keyboards / voice search IME)
    ime_raw="$(settings get secure enabled_input_methods 2>/dev/null | tr -d '\r'):$(settings get secure default_input_method 2>/dev/null | tr -d '\r')"
    printf '%s' "$ime_raw" | tr ':' '\n' | cut -d'/' -f1 | cut -d';' -f1 | sort -u > "$WORKDIR/imes.txt"
    while IFS= read -r imepkg; do
        is_valid_pkg_name "$imepkg" || continue
        append_unique "$WORKDIR/protected_dynamic.txt" "$imepkg"
        printf '%s|Active Input Method (keyboard/voice)\n' "$imepkg" >> "$WORKDIR/protected_reasons.txt"
    done < "$WORKDIR/imes.txt"

    # 5. Active WebView provider
    dumpsys webviewupdate 2>/dev/null | tr -d '\r' | grep -iE 'Current WebView package|Preferred WebView package' \
        | sed 's/.*(//; s/,.*//' | sort -u > "$WORKDIR/webviews.txt"
    while IFS= read -r wvpkg; do
        is_valid_pkg_name "$wvpkg" || continue
        append_unique "$WORKDIR/protected_dynamic.txt" "$wvpkg"
        printf '%s|Active system WebView\n' "$wvpkg" >> "$WORKDIR/protected_reasons.txt"
    done < "$WORKDIR/webviews.txt"

    # 6. Active Accessibility services (never disable TalkBack if enabled!)
    a11y_raw="$(settings get secure enabled_accessibility_services 2>/dev/null | tr -d '\r')"
    printf '%s' "$a11y_raw" | tr ':' '\n' | cut -d'/' -f1 | sort -u > "$WORKDIR/a11y.txt"
    while IFS= read -r apkg; do
        is_valid_pkg_name "$apkg" || continue
        append_unique "$WORKDIR/protected_dynamic.txt" "$apkg"
        printf '%s|Enabled Accessibility service\n' "$apkg" >> "$WORKDIR/protected_reasons.txt"
    done < "$WORKDIR/a11y.txt"

    # 7. Active Screensaver / Dream (e.g., Google Backdrop)
    dream_raw="$(settings get secure screensaver_components 2>/dev/null | tr -d '\r')"
    printf '%s' "$dream_raw" | tr ',:' '\n' | cut -d'/' -f1 | sort -u > "$WORKDIR/dreams.txt"
    while IFS= read -r dpkg; do
        is_valid_pkg_name "$dpkg" || continue
        append_unique "$WORKDIR/protected_dynamic.txt" "$dpkg"
        printf '%s|Active Screensaver / Ambient Mode\n' "$dpkg" >> "$WORKDIR/protected_reasons.txt"
    done < "$WORKDIR/dreams.txt"

    PROTECTED_DYN_SET="$(load_nl_set "$WORKDIR/protected_dynamic.txt")"
}

# ------------------------------------------------------------------------------
# Layer 3: Static Hard-Protected Core, Hardware, & Streaming App Blocklists
# (Separate case arms — NEVER place comments inside backslash-continued lines!)
# ------------------------------------------------------------------------------
is_streaming_app() {
    case "$1" in
        com.netflix.ninja|com.netflix.mediaclient) return 0 ;;
        com.google.android.youtube.tv|com.google.android.youtube.tvmusic|com.google.android.youtube.tvkids|com.google.android.apps.youtube.*) return 0 ;;
        com.google.android.videos) return 0 ;;
        com.amazon.amazonvideo.livingroom|com.amazon.avod.*) return 0 ;;
        com.disney.disneyplus|com.bamtechmedia.*) return 0 ;;
        com.wbd.stream|com.hbo.hbonow|com.hbo.android.*) return 0 ;;
        com.apple.atve.androidtv.appletv) return 0 ;;
        com.spotify.tv.android|com.spotify.music) return 0 ;;
        com.plexapp.android|org.jellyfin.androidtv|com.emby.embyatv) return 0 ;;
        org.xbmc.kodi|org.videolan.vlc|com.mxtech.videoplayer.*|com.brouken.player) return 0 ;;
        tv.twitch.android.app|com.fgl27.twitch|com.kick.mobile) return 0 ;;
        com.crunchyroll.crunchyroid|com.funimation.*) return 0 ;;
        com.paramount.plus*|com.cbs.ott|com.peacocktv.peacockandroid|com.hulu.livingroomplus) return 0 ;;
        com.dazn|com.espn.*|com.vix.androidtv|com.clarovideo.*|com.mercadolibre.android.tv) return 0 ;;
        com.tubitv|tv.pluto.android|com.stremio.one) return 0 ;;
        com.teamsmart.videomanager.tv|com.liskovsoft.smarttubetv*) return 0 ;;
        com.tidal.android*|com.deezer.android.tv|com.soundcloud.*) return 0 ;;
        com.magis.*|com.directv.*|com.movistar.*|com.starplus.*) return 0 ;;
        *) return 1 ;;
    esac
}

is_stock_launcher_pkg() {
    case "$1" in
        com.google.android.tvlauncher|com.google.android.apps.tv.launcherx|com.google.android.leanbacklauncher|com.android.tv.launcher) return 0 ;;
        com.xiaomi.mitv.tvlauncher|com.xiaomi.android.tv.home|com.miui.tv.launcher) return 0 ;;
        com.tcl.home|com.tcl.cyberui) return 0 ;;
        com.sony.dtv.homelauncher|com.sony.tv.home) return 0 ;;
        com.hisense.tv.launcher) return 0 ;;
        com.amazon.tv.launcher) return 0 ;;
        *) return 1 ;;
    esac
}

is_hard_protected_core() {
    case "$1" in
        # Core Android OS & TV Settings
        android|com.android.systemui|com.android.tv.settings|com.android.settings|com.android.tv|com.android.dynsystem) return 0 ;;
        com.android.packageinstaller|com.google.android.packageinstaller|com.android.permissioncontroller|com.google.android.permissioncontroller) return 0 ;;
        com.android.webview|com.google.android.webview|com.android.bluetooth|com.android.bluetoothmidiservice) return 0 ;;
        com.android.shell|com.android.keychain|com.android.certinstaller|com.android.externalstorage|com.android.documentsui) return 0 ;;
        com.android.providers.*|com.android.inputdevices|com.android.inputmethod.*) return 0 ;;
        com.android.networkstack*|com.google.android.networkstack*|com.android.captiveportallogin*|com.google.android.captiveportallogin*) return 0 ;;
        com.android.wifi*|com.google.android.wifi*|com.android.modulemetadata|com.google.android.modulemetadata) return 0 ;;
        com.android.companiondevicemanager|com.android.defcontainer|com.android.backupconfirm|com.android.sharedstoragebackup) return 0 ;;
        com.android.localtransport|com.android.location.fused|com.android.vpndialogs|com.android.intentresolver|com.android.se) return 0 ;;
        com.android.pacprocessor|com.android.proxyhandler|com.android.statementservice) return 0 ;;

        # Google Play, Cast, Remote, Ambient, Voice Search, Setup
        com.google.android.gms|com.google.android.gsf|com.google.android.gsf.login|com.android.vending) return 0 ;;
        com.google.android.ext.services|com.google.android.ext.shared|com.google.android.configupdater|com.google.android.partnersetup) return 0 ;;
        com.google.android.backuptransport|com.google.android.onetimeinitializer|com.google.android.syncadapters.*) return 0 ;;
        com.google.android.setupwizard|com.google.android.tungsten.setupwraith|com.google.android.tv.remote.service) return 0 ;;
        com.google.android.apps.mediashell|com.google.android.tv.mediashell|com.google.android.backdrop) return 0 ;;
        com.google.android.katniss|com.google.android.tts|com.google.android.speech*|com.google.android.sss.*) return 0 ;;

        # Critical OEM, SoC, Miracast, HDMI, DRM, Remote, & OTA Daemons
        mitv.service|xiaomi.tvservice|com.mitv.bspservice|com.mitv.milinkservice|com.mitv.tvlock|com.xiaomi.mitv.res) return 0 ;;
        com.xiaomi.wfdsinkhelperservice|com.xiaomi.mitv.smartshare|com.xiaomi.mitv.miracast|com.xiaomi.mitv.updateservice|com.mitv.upgrader) return 0 ;;
        com.mediatek.*|mediatek.*|com.amlogic.*|com.realtek.*|com.mstar.*|com.hisilicon.*) return 0 ;;
        com.sony.dtv.tvx*|com.sony.dtv.braviasync*|com.sony.dtv.input*|com.hisense.tv.input*) return 0 ;;
        com.nvidia.ota|com.nvidia.shieldtech*|com.nvidia.nvgamecast) return 0 ;;
        *tvinput*|*hdmi*|*widevine*|*miracast*|*wfdsink*|*bluetooth*|*keyguard*|*factorytest*|*factorymenu*) return 0 ;;

        *) return 1 ;;
    esac
}

# Master safety gate for disabling any non-launcher package.
check_safe_to_disable() {
    pkg="$1"
    BLOCK_REASON=""

    if ! is_valid_pkg_name "$pkg"; then
        BLOCK_REASON="Invalid package name"
        return 1
    fi
    if is_hard_protected_core "$pkg"; then
        BLOCK_REASON="Core OS, Google Play, Cast, Remote, Miracast, or hardware daemon"
        return 1
    fi
    if is_streaming_app "$pkg"; then
        BLOCK_REASON="Streaming/media app (untouched by default)"
        return 1
    fi
    if is_stock_launcher_pkg "$pkg"; then
        BLOCK_REASON="Stock TV launcher (protected unless --disable-stock-launcher with verified alternate)"
        return 1
    fi
    if nl_contains "$PROTECTED_DYN_SET" "$pkg"; then
        dyn_reason="$(grep "^${pkg}|" "$WORKDIR/protected_reasons.txt" 2>/dev/null | head -n 1 | cut -d'|' -f2-)"
        BLOCK_REASON="${dyn_reason:-Dynamically protected active component on this TV}"
        return 1
    fi
    return 0
}

# ------------------------------------------------------------------------------
# Verified Curated Bloat Catalog (Tiered + Android Version-Gated + OEM-Aware)
# Output format per line: pkg|tier|reason
# ------------------------------------------------------------------------------
build_bloat_catalog() {
    : > "$WORKDIR/catalog.txt"

    # Universal Safe (Android 7 -> 16+)
    cat >> "$WORKDIR/catalog.txt" <<'EOF'
com.google.android.feedback|safe|Google bug/ANR telemetry reporter
com.android.printspooler|safe|Android printer spooler (unused on TVs)
com.android.bips|safe|Built-in Print Service (unused on TVs)
com.android.dreams.basic|safe|Legacy AOSP basic screensaver (keeps Google Backdrop)
com.android.dreams.phototable|safe|Legacy AOSP Photo Table screensaver
com.google.android.music|safe|Discontinued Google Play Music app
com.google.android.apps.tachyon|safe|Preloaded Google Duo/Meet on TV
EOF

    # Android 12+ (API 31+) Google Ad/Personalization/Health Bloat
    if [ "$DEV_SDK" -ge 31 ]; then
        cat >> "$WORKDIR/catalog.txt" <<'EOF'
com.google.android.adservices.api|safe|Android AdServices / Privacy Sandbox background API
com.google.android.ondevicepersonalization.services|safe|On-device ad personalization service
com.google.android.federatedcompute|safe|Background federated ML telemetry compute
com.google.android.healthconnect.controller|safe|Health Connect controller (unused on TVs)
EOF
    fi

    # OEM-Specific Verified Safe Bloat
    case "$OEM_PROFILE" in
        xiaomi)
            cat >> "$WORKDIR/catalog.txt" <<'EOF'
com.xiaomi.statistic|safe|Xiaomi telemetry and statistics daemon
com.miui.tv.analytics|safe|MIUI TV analytics daemon
com.mitv.tvhome.atv|safe|Xiaomi PatchWall ATV hub
com.mitv.tvhome.michannel|safe|Xiaomi Mi Channel ad hub
com.mitv.tvhome.mitvplus|safe|Xiaomi TV+ promotional channels
com.mitv.dream|safe|Xiaomi promotional screensaver (keeps Google Backdrop)
com.mitv.gallery|safe|Xiaomi Gallery bloat app
com.mitv.videoplayer|safe|Xiaomi promotional video player
com.xiaomi.mimusic2|safe|Xiaomi Mi Music app
com.xiaomi.mitv.mediaexplorer|safe|Xiaomi Media Explorer
com.xiaomi.mitv.tvmanager|safe|Xiaomi TV Manager booster bloat
com.mi.global.bbs|safe|Xiaomi Community forum app
com.xiaomi.mibox.gamecenter|safe|Xiaomi Game Center promo hub
com.mitv.care|safe|Xiaomi Care promo app
EOF
            ;;
        tcl)
            cat >> "$WORKDIR/catalog.txt" <<'EOF'
com.tcl.browser|safe|TCL preloaded browser
com.tcl.channel|safe|TCL Channel promotional hub
com.tcl.tv.en|safe|TCL Live promotional hub
com.tcl.userms|safe|TCL user telemetry/metrics daemon
com.tcl.appcenter|safe|TCL secondary App Center
com.tcl.guard|safe|TCL TV Guard booster bloat
com.tcl.partnercustomizer|safe|TCL partner promotional customizer
com.tcl.eshop|safe|TCL retail/shop demo app
EOF
            ;;
        sony)
            cat >> "$WORKDIR/catalog.txt" <<'EOF'
com.sony.dtv.services.commercialdisplay|safe|Sony commercial display demo service
com.sony.dtv.demoservice|safe|Sony retail demo service
com.sony.dtv.recommendationservice|safe|Sony promotional recommendation daemon
com.sony.dtv.shopdemo|safe|Sony in-store shop demo
EOF
            ;;
        hisense)
            cat >> "$WORKDIR/catalog.txt" <<'EOF'
com.hisense.retaildemo|safe|Hisense retail demo app
com.hisense.store|safe|Hisense secondary app store
com.hisense.adservice|safe|Hisense ad service daemon
com.hisense.logservice|safe|Hisense telemetry log daemon
EOF
            ;;
        philips)
            cat >> "$WORKDIR/catalog.txt" <<'EOF'
org.droidtv.demoservice|safe|Philips retail demo service
org.droidtv.eum|safe|Philips built-in e-manual bloat
com.tpvision.analytics|safe|TPV analytics daemon
EOF
            ;;
    esac

    # Debloat Tier (Optional heavier RAM savings for low-RAM TVs)
    cat >> "$WORKDIR/catalog.txt" <<'EOF'
com.google.android.tvrecommendations|debloat|Stock home recommendation/ad engine (note: also disables Watch Next)
com.google.android.leanbacklauncher.recommendations|debloat|Legacy Android TV recommendation service
com.google.android.play.games|debloat|Google Play Games background service
com.google.android.marvin.talkback|debloat|Android Accessibility Suite (skipped automatically if enabled)
com.android.calendar|debloat|Unused AOSP Calendar remnant
com.android.contacts|debloat|Unused AOSP Contacts remnant
EOF

    if [ "$OEM_PROFILE" = "nvidia" ]; then
        printf '%s\n' 'com.nvidia.tegrazone3|debloat|NVIDIA TegraZone / Games hub' >> "$WORKDIR/catalog.txt"
    fi
}

analyze_packages() {
    : > "$WORKDIR/safe_candidates.txt"
    : > "$WORKDIR/debloat_candidates.txt"
    : > "$WORKDIR/already_disabled.txt"
    : > "$WORKDIR/skipped_protected.txt"
    : > "$WORKDIR/stock_launchers_enabled.txt"
    : > "$WORKDIR/streaming_found.txt"
    : > "$WORKDIR/unknown_oem.txt"
    : > "$WORKDIR/catalog_pkgs.txt"

    while IFS='|' read -r pkg tier reason; do
        [ -n "$pkg" ] || continue
        printf '%s\n' "$pkg" >> "$WORKDIR/catalog_pkgs.txt"

        if nl_contains "$PKGS_DISABLED_SET" "$pkg"; then
            printf '%s|%s|%s\n' "$pkg" "$tier" "$reason" >> "$WORKDIR/already_disabled.txt"
            continue
        fi
        if ! nl_contains "$PKGS_ENABLED_SET" "$pkg"; then
            continue
        fi

        if ! check_safe_to_disable "$pkg"; then
            printf '%s|%s|%s\n' "$pkg" "$tier" "$BLOCK_REASON" >> "$WORKDIR/skipped_protected.txt"
            continue
        fi

        ram_mb="$(get_pkg_ram_mb "$pkg")"
        if [ "$tier" = "safe" ]; then
            printf '%s|%s|%s\n' "$pkg" "$ram_mb" "$reason" >> "$WORKDIR/safe_candidates.txt"
        else
            printf '%s|%s|%s\n' "$pkg" "$ram_mb" "$reason" >> "$WORKDIR/debloat_candidates.txt"
        fi
    done < "$WORKDIR/catalog.txt"

    CATALOG_PKGS_SET="$(load_nl_set "$WORKDIR/catalog_pkgs.txt")"

    while IFS= read -r epkg; do
        [ -n "$epkg" ] || continue
        if is_stock_launcher_pkg "$epkg"; then
            printf '%s\n' "$epkg" >> "$WORKDIR/stock_launchers_enabled.txt"
        fi
        if is_streaming_app "$epkg"; then
            printf '%s\n' "$epkg" >> "$WORKDIR/streaming_found.txt"
            continue
        fi

        case "$epkg" in
            android|com.android.*|com.google.*|android.ext.*|android.auto_generated_*) continue ;;
        esac
        if is_hard_protected_core "$epkg"; then continue; fi
        if is_stock_launcher_pkg "$epkg"; then continue; fi
        if nl_contains "$PROTECTED_DYN_SET" "$epkg"; then continue; fi
        if nl_contains "$CATALOG_PKGS_SET" "$epkg"; then continue; fi
        if nl_contains "$PKGS_SYSTEM_SET" "$epkg"; then
            ram_mb="$(get_pkg_ram_mb "$epkg")"
            printf '%s|%s\n' "$ram_mb" "$epkg" >> "$WORKDIR/unknown_oem_unsorted.txt"
        fi
    done < "$WORKDIR/pkgs_enabled.txt"

    if [ -f "$WORKDIR/unknown_oem_unsorted.txt" ]; then
        sort -t'|' -k1,1nr -k2,2 "$WORKDIR/unknown_oem_unsorted.txt" | head -n 25 > "$WORKDIR/unknown_oem.txt"
    fi
}

verify_alternate_launcher() {
    ALT_CHECK_ERR=""
    if ! list_contains "$WORKDIR/pkgs_enabled.txt" "$ALT_LAUNCHER"; then
        ALT_CHECK_ERR="Alternate launcher '$ALT_LAUNCHER' is not installed or not enabled"
        return 1
    fi
    if is_stock_launcher_pkg "$ALT_LAUNCHER"; then
        ALT_CHECK_ERR="Alternate launcher '$ALT_LAUNCHER' is itself a stock launcher"
        return 1
    fi

    ALT_HOME_ACTIVITY=""
    if [ "$DEV_SDK" -ge 28 ]; then
        ALT_HOME_ACTIVITY="$(pm query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null \
            | tr -d '\r' | grep "${ALT_LAUNCHER}/" | sed 's/^[[:space:]]*//' | head -n 1)"
    fi
    if [ -z "$ALT_HOME_ACTIVITY" ]; then
        if dumpsys package "$ALT_LAUNCHER" 2>/dev/null | tr -d '\r' | grep -q 'android.intent.category.HOME'; then
            ALT_HOME_ACTIVITY="$(cmd package resolve-activity --brief "$ALT_LAUNCHER" 2>/dev/null | tr -d '\r' | grep '/' | tail -n 1)"
            if [ -z "$ALT_HOME_ACTIVITY" ] && [ "$ALT_LAUNCHER" = "$AURA_PKG" ]; then
                ALT_HOME_ACTIVITY="$AURA_HOME_COMPONENT"
            fi
        fi
    fi

    if [ -z "$ALT_HOME_ACTIVITY" ]; then
        ALT_CHECK_ERR="Package '$ALT_LAUNCHER' does not expose an enabled android.intent.category.HOME activity"
        return 1
    fi
    return 0
}

# ------------------------------------------------------------------------------
# Rollback Snapshot Writer (Ordered: 1. pm enable, 2. settings, 3. default Home)
# ------------------------------------------------------------------------------
init_backup_session() {
    ts="$(date '+%Y%m%d-%H%M%S' 2>/dev/null || echo 'snapshot')"
    safe_model="$(printf '%s' "${DEV_MODEL:-tv}" | tr -c 'a-zA-Z0-9._-' '_' | sed 's/_*$//')"
    BACKUP_DIR="$REMOTE_BACKUP_ROOT/${safe_model}-${ts}"
    mkdir -p "$BACKUP_DIR" || die "Cannot create backup directory $BACKUP_DIR"

    RESTORE_FILE="$BACKUP_DIR/restore.sh"
    STATE_FILE="$BACKUP_DIR/state.env"
    BACKUP_LABEL="${safe_model}-${ts}"

    : > "$WORKDIR/restore_pkgs.txt"
    : > "$WORKDIR/restore_settings.txt"
    : > "$WORKDIR/restore_home.txt"

    cat > "$STATE_FILE" <<EOF
# Aura TV Tune-Up Rollback Snapshot
CREATED_AT='$ts'
DEVICE_MODEL='$(printf '%s' "$DEV_MODEL" | sed "s/'//g")'
ANDROID_RELEASE='$DEV_RELEASE'
SDK_INT='$DEV_SDK'
DEFAULT_HOME_COMP='$DEFAULT_HOME_COMP'
PREV_ANIM_W='$ANIM_W'
PREV_ANIM_T='$ANIM_T'
PREV_ANIM_D='$ANIM_D'
PREV_TELEM_ERR='$TELEM_ERR'
PREV_NOTIF_LISTENERS='$NOTIF_LISTENERS'
EOF

    printf '%s\n' "$BACKUP_DIR" > "$REMOTE_BACKUP_ROOT/LATEST"
    flush_restore_script
}

flush_restore_script() {
    cat > "$RESTORE_FILE" <<EOF
#!/system/bin/sh
# Standalone rollback script generated by Aura TV Tune-Up v${SCRIPT_VERSION}
# Device: ${DEV_MODEL} (Android ${DEV_RELEASE}, API ${DEV_SDK}) — ${BACKUP_LABEL}
set -u
echo "Restoring Aura TV Tune-Up snapshot (${BACKUP_LABEL})..."
EOF
    if [ -s "$WORKDIR/restore_pkgs.txt" ]; then
        printf '# 1. Re-enable packages\n' >> "$RESTORE_FILE"
        cat "$WORKDIR/restore_pkgs.txt" >> "$RESTORE_FILE"
    fi
    if [ -s "$WORKDIR/restore_settings.txt" ]; then
        printf '# 2. Restore system settings & listeners\n' >> "$RESTORE_FILE"
        cat "$WORKDIR/restore_settings.txt" >> "$RESTORE_FILE"
    fi
    if [ -s "$WORKDIR/restore_home.txt" ]; then
        printf '# 3. Restore previous default Home activity\n' >> "$RESTORE_FILE"
        cat "$WORKDIR/restore_home.txt" >> "$RESTORE_FILE"
    fi
    printf 'echo "Rollback complete."\n' >> "$RESTORE_FILE"
    chmod 755 "$RESTORE_FILE" 2>/dev/null || true
}

record_restore_pkg() {
    append_unique "$WORKDIR/restore_pkgs.txt" "pm enable '$1' >/dev/null 2>&1 || true"
    flush_restore_script
}

record_restore_setting_cmd() {
    append_unique "$WORKDIR/restore_settings.txt" "$1"
    flush_restore_script
}

record_restore_setting() {
    if [ -z "$3" ] || [ "$3" = "null" ]; then
        record_restore_setting_cmd "settings delete $1 '$2' >/dev/null 2>&1 || true"
    else
        safe_val="$(printf '%s' "$3" | sed "s/'/'\\\\''/g")"
        record_restore_setting_cmd "settings put $1 '$2' '$safe_val' >/dev/null 2>&1 || true"
    fi
}

record_restore_home() {
    [ -n "$1" ] || return 0
    append_unique "$WORKDIR/restore_home.txt" "cmd package set-home-activity '$1' >/dev/null 2>&1 || true"
    flush_restore_script
}

# ------------------------------------------------------------------------------
# Mutation Helpers (Each Logs Exact Undo Command Before Mutating)
# ------------------------------------------------------------------------------
disable_package_safe() {
    pkg="$1"
    record_restore_pkg "$pkg"
    if pm disable-user --user 0 "$pkg" >/dev/null 2>&1; then
        am force-stop "$pkg" >/dev/null 2>&1 || true
        return 0
    fi
    return 1
}

apply_system_optimizations() {
    # 1. Animation scales (0.5x default — snappy without breaking Compose/app spinners)
    if [ "$KEEP_ANIMATIONS" -eq 0 ]; then
        record_restore_setting global window_animation_scale "$ANIM_W"
        record_restore_setting global transition_animation_scale "$ANIM_T"
        record_restore_setting global animator_duration_scale "$ANIM_D"
        settings put global window_animation_scale "$ANIM_SCALE" >/dev/null 2>&1 || true
        settings put global transition_animation_scale "$ANIM_SCALE" >/dev/null 2>&1 || true
        settings put global animator_duration_scale "$ANIM_SCALE" >/dev/null 2>&1 || true
        ACTIONS_APPLIED=$(( ACTIONS_APPLIED + 1 ))
        printf 'set_animations|%s\n' "$ANIM_SCALE" >> "$WORKDIR/applied_actions.txt"
    fi

    # 2. Disable error-report upload popups (reversible)
    record_restore_setting global send_action_app_error "$TELEM_ERR"
    settings put global send_action_app_error 0 >/dev/null 2>&1 || true
    ACTIONS_APPLIED=$(( ACTIONS_APPLIED + 1 ))
    printf 'disable_error_reporting|0\n' >> "$WORKDIR/applied_actions.txt"

    # 3. Trim app caches & best-effort flash fstrim
    if [ "$SKIP_CACHE_TRIM" -eq 0 ]; then
        pm trim-caches 999G >/dev/null 2>&1 || pm trim-caches 100000000000 >/dev/null 2>&1 || true
        sm fstrim >/dev/null 2>&1 || true
        ACTIONS_APPLIED=$(( ACTIONS_APPLIED + 1 ))
        printf 'trim_caches|ok\n' >> "$WORKDIR/applied_actions.txt"
    fi

    # 4. If Aura TV is already installed, protect it from idle/standby throttling
    if [ "$AURA_INSTALLED" -eq 1 ]; then
        dumpsys deviceidle whitelist "+$AURA_PKG" >/dev/null 2>&1 || true
        if [ "$DEV_SDK" -ge 28 ]; then
            am set-standby-bucket "$AURA_PKG" active >/dev/null 2>&1 || true
            appops set "$AURA_PKG" RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1 || true
        else
            appops set "$AURA_PKG" RUN_IN_BACKGROUND allow >/dev/null 2>&1 || true
        fi
        printf 'whitelist_aura|%s\n' "$AURA_PKG" >> "$WORKDIR/applied_actions.txt"
    fi
}

apply_aura_prep() {
    pm list packages -e 2>/dev/null | tr -d '\r' | sed 's/^package://' | sort > "$WORKDIR/pkgs_enabled.txt"
    if ! list_contains "$WORKDIR/pkgs_enabled.txt" "$AURA_PKG"; then
        warn "Aura TV ($AURA_PKG) is not installed on this TV yet. Pass an APK path to --prep-aura <apk> or install it first."
        printf 'aura_prep|not_installed\n' >> "$WORKDIR/applied_actions.txt"
        return 0
    fi
    AURA_INSTALLED=1

    # 1. Pre-compile ART profile for faster cold start on slow eMMC TVs (API 24+)
    if cmd package compile -m speed-profile "$AURA_PKG" >/dev/null 2>&1; then
        printf 'aura_art_compile|speed-profile\n' >> "$WORKDIR/applied_actions.txt"
    fi

    # 2. Whitelist from Doze / App Standby / Background restrictions
    dumpsys deviceidle whitelist "+$AURA_PKG" >/dev/null 2>&1 || true
    if [ "$DEV_SDK" -ge 28 ]; then
        am set-standby-bucket "$AURA_PKG" active >/dev/null 2>&1 || true
        appops set "$AURA_PKG" RUN_ANY_IN_BACKGROUND allow >/dev/null 2>&1 || true
    else
        appops set "$AURA_PKG" RUN_IN_BACKGROUND allow >/dev/null 2>&1 || true
    fi
    printf 'aura_standby_whitelist|ok\n' >> "$WORKDIR/applied_actions.txt"

    # 3. Grant Now Playing Notification Listener (API 28+ cmd, API 24-27 safe Settings.Secure)
    if [ "$AURA_NOW_PLAYING" -eq 0 ]; then
        if [ "$DEV_SDK" -ge 28 ]; then
            record_restore_setting_cmd "cmd notification disallow_listener '$AURA_NOTIF_LISTENER' >/dev/null 2>&1 || true"
            if cmd notification allow_listener "$AURA_NOTIF_LISTENER" >/dev/null 2>&1; then
                AURA_NOW_PLAYING=1
                printf 'aura_now_playing|granted_cmd\n' >> "$WORKDIR/applied_actions.txt"
            fi
        fi
        if [ "$AURA_NOW_PLAYING" -eq 0 ]; then
            record_restore_setting secure enabled_notification_listeners "$NOTIF_LISTENERS"
            if [ -z "$NOTIF_LISTENERS" ] || [ "$NOTIF_LISTENERS" = "null" ]; then
                new_nl="$AURA_NOTIF_LISTENER"
            else
                new_nl="${NOTIF_LISTENERS}:${AURA_NOTIF_LISTENER}"
            fi
            if settings put secure enabled_notification_listeners "$new_nl" >/dev/null 2>&1; then
                AURA_NOW_PLAYING=1
                printf 'aura_now_playing|granted_settings\n' >> "$WORKDIR/applied_actions.txt"
            fi
        fi
    else
        printf 'aura_now_playing|already_granted\n' >> "$WORKDIR/applied_actions.txt"
    fi

    # 4. Non-destructive default Home request (keeps stock launcher enabled unless opted in)
    if [ -n "$DEFAULT_HOME_COMP" ] && [ "$DEFAULT_HOME_COMP" != "$AURA_HOME_COMPONENT" ]; then
        record_restore_home "$DEFAULT_HOME_COMP"
    fi
    if cmd package set-home-activity "$AURA_HOME_COMPONENT" >/dev/null 2>&1; then
        printf 'aura_set_home|ok\n' >> "$WORKDIR/applied_actions.txt"
    else
        printf 'aura_set_home|oem_managed\n' >> "$WORKDIR/applied_actions.txt"
    fi
}

apply_optional_stock_launcher_disable() {
    [ "$DISABLE_STOCK_LAUNCHER" -eq 1 ] || return 0

    if ! verify_alternate_launcher; then
        warn "Refusing to disable stock launcher: $ALT_CHECK_ERR"
        printf 'stock_launcher_disable|refused:%s\n' "$ALT_CHECK_ERR" >> "$WORKDIR/applied_actions.txt"
        return 0
    fi

    if [ -n "$DEFAULT_HOME_COMP" ]; then
        record_restore_home "$DEFAULT_HOME_COMP"
    fi

    while IFS= read -r slpkg; do
        [ -n "$slpkg" ] || continue
        [ "$slpkg" = "$ALT_LAUNCHER" ] && continue
        if disable_package_safe "$slpkg"; then
            PKGS_DISABLED_COUNT=$(( PKGS_DISABLED_COUNT + 1 ))
            printf '%s|stock_launcher\n' "$slpkg" >> "$WORKDIR/disabled_now.txt"
        fi
    done < "$WORKDIR/stock_launchers_enabled.txt"

    if [ -n "$ALT_HOME_ACTIVITY" ]; then
        cmd package set-home-activity "$ALT_HOME_ACTIVITY" >/dev/null 2>&1 || true
    fi
}

# ------------------------------------------------------------------------------
# Output Formatters (Human-Readable & Strictly Valid JSON for AI Agents)
# ------------------------------------------------------------------------------
print_json_string_array() {
    printf '['
    first=1
    if [ -f "$1" ]; then
        while IFS= read -r item; do
            [ -n "$item" ] || continue
            [ "$first" -eq 1 ] || printf ','
            first=0
            printf '"%s"' "$(json_escape "$item")"
        done < "$1"
    fi
    printf ']'
}

print_json_candidates() {
    printf '['
    first=1
    if [ -f "$1" ]; then
        while IFS='|' read -r pkg ram reason; do
            [ -n "$pkg" ] || continue
            [ "$first" -eq 1 ] || printf ','
            first=0
            printf '{"package":"%s","ram_mb":%s,"reason":"%s"}' \
                "$(json_escape "$pkg")" "${ram:-0}" "$(json_escape "$reason")"
        done < "$1"
    fi
    printf ']'
}

print_json_already_disabled() {
    printf '['
    first=1
    if [ -f "$1" ]; then
        while IFS='|' read -r pkg tier reason; do
            [ -n "$pkg" ] || continue
            [ "$first" -eq 1 ] || printf ','
            first=0
            printf '{"package":"%s","tier":"%s","reason":"%s"}' \
                "$(json_escape "$pkg")" "$(json_escape "$tier")" "$(json_escape "$reason")"
        done < "$1"
    fi
    printf ']'
}

print_json_top_ram() {
    printf '['
    first=1
    count=0
    if [ -f "$WORKDIR/mem_pss.txt" ]; then
        while IFS='|' read -r mb proc base; do
            [ -n "$proc" ] || continue
            count=$(( count + 1 ))
            [ "$count" -le 15 ] || break
            cat_tag="other"
            if is_hard_protected_core "$base" || list_contains "$WORKDIR/protected_dynamic.txt" "$base"; then
                cat_tag="protected"
            elif is_streaming_app "$base"; then
                cat_tag="streaming"
            elif is_stock_launcher_pkg "$base"; then
                cat_tag="stock_launcher"
            elif grep -q "^${base}|" "$WORKDIR/catalog.txt" 2>/dev/null; then
                cat_tag="known_bloat"
            fi
            [ "$first" -eq 1 ] || printf ','
            first=0
            printf '{"process":"%s","package":"%s","pss_mb":%s,"category":"%s"}' \
                "$(json_escape "$proc")" "$(json_escape "$base")" "${mb:-0}" "$cat_tag"
        done < "$WORKDIR/mem_pss.txt"
    fi
    printf ']'
}

print_json_unknown_oem() {
    printf '['
    first=1
    if [ -f "$WORKDIR/unknown_oem.txt" ]; then
        while IFS='|' read -r ram pkg; do
            [ -n "$pkg" ] || continue
            [ "$first" -eq 1 ] || printf ','
            first=0
            printf '{"package":"%s","ram_mb":%s}' "$(json_escape "$pkg")" "${ram:-0}"
        done < "$WORKDIR/unknown_oem.txt"
    fi
    printf ']'
}

print_scan_or_plan_json() {
    printf '{'
    printf '"tool":"aura-tv-tuneup","version":"%s","mode":"%s","profile":"%s","status":"ok",' \
        "$SCRIPT_VERSION" "$MODE" "$PROFILE"
    printf '"device":{'
    printf '"manufacturer":"%s","brand":"%s","model":"%s","device":"%s",' \
        "$(json_escape "$DEV_MANUFACTURER")" "$(json_escape "$DEV_BRAND")" \
        "$(json_escape "$DEV_MODEL")" "$(json_escape "$DEV_DEVICE")"
    printf '"android_release":"%s","sdk_int":%s,"abi":"%s","is_tv":%s,"oem_profile":"%s",' \
        "$(json_escape "$DEV_RELEASE")" "$DEV_SDK" "$(json_escape "$DEV_ABI")" \
        "$([ "$IS_TV" -eq 1 ] && echo true || echo false)" "$OEM_PROFILE"
    printf '"ram_total_mb":%s,"ram_available_mb":%s,"storage_total_mb":%s,"storage_available_mb":%s,' \
        "$RAM_TOTAL_MB" "$RAM_AVAIL_MB" "$STORAGE_TOTAL_MB" "$STORAGE_AVAIL_MB"
    printf '"default_home":"%s","aura_installed":%s,"aura_now_playing_granted":%s,' \
        "$(json_escape "$DEFAULT_HOME_COMP")" \
        "$([ "$AURA_INSTALLED" -eq 1 ] && echo true || echo false)" \
        "$([ "$AURA_NOW_PLAYING" -eq 1 ] && echo true || echo false)"
    printf '"animation_scales":{"window":"%s","transition":"%s","animator":"%s"}' \
        "$(json_escape "$ANIM_W")" "$(json_escape "$ANIM_T")" "$(json_escape "$ANIM_D")"
    printf '},'
    printf '"installed_launchers":'; print_json_string_array "$WORKDIR/home_launchers.txt"; printf ','
    printf '"stock_launchers_enabled":'; print_json_string_array "$WORKDIR/stock_launchers_enabled.txt"; printf ','
    printf '"top_ram_processes":'; print_json_top_ram; printf ','
    printf '"safe_candidates":'; print_json_candidates "$WORKDIR/safe_candidates.txt"; printf ','
    printf '"debloat_candidates":'; print_json_candidates "$WORKDIR/debloat_candidates.txt"; printf ','
    printf '"already_disabled":'; print_json_already_disabled "$WORKDIR/already_disabled.txt"; printf ','
    printf '"streaming_apps_protected":'; print_json_string_array "$WORKDIR/streaming_found.txt"; printf ','
    printf '"protected_dynamic":'; print_json_string_array "$WORKDIR/protected_dynamic.txt"; printf ','
    printf '"unknown_oem_packages":'; print_json_unknown_oem
    printf '}\n'
}

print_scan_or_plan_human() {
    printf '============================================================\n'
    printf ' Aura TV Tune-Up v%s  [%s | profile: %s]\n' "$SCRIPT_VERSION" "$MODE" "$PROFILE"
    printf '============================================================\n'
    printf 'Device      : %s %s (%s)\n' "$DEV_MANUFACTURER" "$DEV_MODEL" "$DEV_DEVICE"
    printf 'Android     : %s (API %s) | ABI: %s | OEM profile: %s\n' "$DEV_RELEASE" "$DEV_SDK" "$DEV_ABI" "$OEM_PROFILE"
    printf 'TV Hardware : %s\n' "$([ "$IS_TV" -eq 1 ] && echo 'Yes (Leanback/TV)' || echo 'No (Non-TV device!)')"
    printf 'Memory      : %s MB available / %s MB total\n' "$RAM_AVAIL_MB" "$RAM_TOTAL_MB"
    printf 'Storage     : %s MB free / %s MB total (/data)\n' "$STORAGE_AVAIL_MB" "$STORAGE_TOTAL_MB"
    printf 'Default Home: %s\n' "${DEFAULT_HOME_COMP:-<none>}"
    printf 'Aura TV     : installed=%s | Now Playing access=%s\n' \
        "$([ "$AURA_INSTALLED" -eq 1 ] && echo yes || echo no)" \
        "$([ "$AURA_NOW_PLAYING" -eq 1 ] && echo yes || echo no)"
    printf 'Animations  : window=%s transition=%s animator=%s\n' "${ANIM_W:-default}" "${ANIM_T:-default}" "${ANIM_D:-default}"

    printf '\n--- Top Running Processes (PSS RAM) ---\n'
    count=0
    while IFS='|' read -r mb proc base; do
        [ -n "$proc" ] || continue
        count=$(( count + 1 ))
        [ "$count" -le 12 ] || break
        printf '  %4s MB  %s\n' "$mb" "$proc"
    done < "$WORKDIR/mem_pss.txt"

    safe_cnt="$(wc -l < "$WORKDIR/safe_candidates.txt" | tr -cd '0-9')"
    debloat_cnt="$(wc -l < "$WORKDIR/debloat_candidates.txt" | tr -cd '0-9')"
    already_cnt="$(wc -l < "$WORKDIR/already_disabled.txt" | tr -cd '0-9')"
    stream_cnt="$(wc -l < "$WORKDIR/streaming_found.txt" | tr -cd '0-9')"
    dyn_cnt="$(wc -l < "$WORKDIR/protected_dynamic.txt" | tr -cd '0-9')"
    unk_cnt="$(wc -l < "$WORKDIR/unknown_oem.txt" | tr -cd '0-9')"

    printf '\n--- Safe Bloat Candidates (%s) ---\n' "${safe_cnt:-0}"
    if [ "${safe_cnt:-0}" -eq 0 ]; then
        printf '  (none — already clean!)\n'
    else
        while IFS='|' read -r pkg ram reason; do
            printf '  [safe]    %-44s (%s MB)  %s\n' "$pkg" "$ram" "$reason"
        done < "$WORKDIR/safe_candidates.txt"
    fi

    if [ "${debloat_cnt:-0}" -gt 0 ]; then
        printf '\n--- Optional Debloat-Tier Candidates (%s, only with --profile debloat) ---\n' "$debloat_cnt"
        while IFS='|' read -r pkg ram reason; do
            printf '  [debloat] %-44s (%s MB)  %s\n' "$pkg" "$ram" "$reason"
        done < "$WORKDIR/debloat_candidates.txt"
    fi

    if [ "${already_cnt:-0}" -gt 0 ]; then
        printf '\n--- Already Disabled Bloat (%s) ---\n' "$already_cnt"
        while IFS='|' read -r pkg tier reason; do
            printf '  [done]    %s\n' "$pkg"
        done < "$WORKDIR/already_disabled.txt"
    fi

    printf '\n--- Safety Protections Active ---\n'
    printf '  Streaming apps untouched (%s): ' "${stream_cnt:-0}"
    if [ "${stream_cnt:-0}" -gt 0 ]; then
        tr '\n' ' ' < "$WORKDIR/streaming_found.txt"; printf '\n'
    else
        printf 'none detected\n'
    fi
    printf '  Dynamic hardware/OS guards (%s): ' "${dyn_cnt:-0}"
    tr '\n' ' ' < "$WORKDIR/protected_dynamic.txt"; printf '\n'
    printf '  Stock launchers enabled: '
    if [ -s "$WORKDIR/stock_launchers_enabled.txt" ]; then
        tr '\n' ' ' < "$WORKDIR/stock_launchers_enabled.txt"; printf ' (kept enabled unless --disable-stock-launcher)\n'
    else
        printf 'none enabled\n'
    fi

    if [ "${unk_cnt:-0}" -gt 0 ]; then
        printf '\n--- Unknown Vendor System Packages (%s, untouched — review with agent/human) ---\n' "$unk_cnt"
        while IFS='|' read -r ram pkg; do
            printf '  [review]  %-44s (%s MB)\n' "$pkg" "$ram"
        done < "$WORKDIR/unknown_oem.txt"
    fi

    if [ "$MODE" = "plan" ]; then
        printf '\n--- Dry-Run Plan (--profile %s) ---\n' "$PROFILE"
        if [ "$KEEP_ANIMATIONS" -eq 0 ]; then
            printf '  * Set animation scales (window/transition/animator) -> %s\n' "$ANIM_SCALE"
        fi
        printf '  * Set send_action_app_error -> 0\n'
        if [ "$SKIP_CACHE_TRIM" -eq 0 ]; then
            printf '  * Trim app caches (pm trim-caches) + best-effort sm fstrim\n'
        fi
        printf '  * Disable %s safe-tier package(s) via reversible `pm disable-user --user 0`\n' "${safe_cnt:-0}"
        if [ "$PROFILE" = "debloat" ]; then
            printf '  * Disable %s debloat-tier package(s) via reversible `pm disable-user --user 0`\n' "${debloat_cnt:-0}"
        fi
        if [ "$DISABLE_STOCK_LAUNCHER" -eq 1 ]; then
            if verify_alternate_launcher; then
                printf '  * Disable enabled stock launcher(s) (verified alternate: %s)\n' "$ALT_HOME_ACTIVITY"
            else
                printf '  * SKIP stock launcher disable (safety guard: %s)\n' "$ALT_CHECK_ERR"
            fi
        else
            printf '  * Keep stock TV launcher enabled\n'
        fi
        printf '\nNo changes were made (dry-run).\n'
    fi
}

print_mutation_result() {
    ram_avail_after_kb="$(grep '^MemAvailable:' /proc/meminfo 2>/dev/null | sed 's/[^0-9]//g' | head -n 1)"
    [ -n "$ram_avail_after_kb" ] || ram_avail_after_kb="$(grep '^MemFree:' /proc/meminfo 2>/dev/null | sed 's/[^0-9]//g' | head -n 1)"
    RAM_AFTER_MB=$(( ${ram_avail_after_kb:-0} / 1024 ))

    if [ "$OUTPUT_JSON" -eq 1 ]; then
        printf '{'
        printf '"tool":"aura-tv-tuneup","version":"%s","mode":"%s","profile":"%s","status":"ok",' \
            "$SCRIPT_VERSION" "$MODE" "$PROFILE"
        printf '"device_model":"%s","sdk_int":%s,' "$(json_escape "$DEV_MODEL")" "$DEV_SDK"
        printf '"ram_available_before_mb":%s,"ram_available_after_mb":%s,' "$RAM_AVAIL_MB" "$RAM_AFTER_MB"
        printf '"packages_disabled_count":%s,' "$PKGS_DISABLED_COUNT"
        printf '"packages_disabled":['
        first=1
        if [ -f "$WORKDIR/disabled_now.txt" ]; then
            while IFS='|' read -r pkg why; do
                [ -n "$pkg" ] || continue
                [ "$first" -eq 1 ] || printf ','
                first=0
                printf '{"package":"%s","tier":"%s"}' "$(json_escape "$pkg")" "$(json_escape "$why")"
            done < "$WORKDIR/disabled_now.txt"
        fi
        printf '],"actions":['
        first=1
        if [ -f "$WORKDIR/applied_actions.txt" ]; then
            while IFS='|' read -r act detail; do
                [ -n "$act" ] || continue
                [ "$first" -eq 1 ] || printf ','
                first=0
                printf '{"action":"%s","detail":"%s"}' "$(json_escape "$act")" "$(json_escape "$detail")"
            done < "$WORKDIR/applied_actions.txt"
        fi
        printf '],"restore_script":"%s"}\n' "$(json_escape "$RESTORE_FILE")"
        return 0
    fi

    printf '============================================================\n'
    printf ' Aura TV Tune-Up Complete [%s | profile: %s]\n' "$MODE" "$PROFILE"
    printf '============================================================\n'
    printf 'Device          : %s %s (Android %s, API %s)\n' "$DEV_MANUFACTURER" "$DEV_MODEL" "$DEV_RELEASE" "$DEV_SDK"
    printf 'Available RAM   : %s MB -> %s MB\n' "$RAM_AVAIL_MB" "$RAM_AFTER_MB"
    printf 'Disabled pkgs   : %s\n' "$PKGS_DISABLED_COUNT"
    if [ -s "$WORKDIR/disabled_now.txt" ]; then
        while IFS='|' read -r pkg why; do
            printf '  - %s (%s)\n' "$pkg" "$why"
        done < "$WORKDIR/disabled_now.txt"
    fi
    if [ -s "$WORKDIR/applied_actions.txt" ]; then
        printf 'System actions  :\n'
        while IFS='|' read -r act detail; do
            printf '  - %s: %s\n' "$act" "$detail"
        done < "$WORKDIR/applied_actions.txt"
    fi
    printf 'Rollback script : %s\n' "$RESTORE_FILE"
    printf 'Undo on device  : sh %s\n' "$RESTORE_FILE"
}

run_on_device() {
    WORKDIR="/data/local/tmp/.aura_tuneup_$$"
    mkdir -p "$WORKDIR" || die "Cannot create temporary working directory $WORKDIR"
    trap cleanup_workdir EXIT INT TERM

    if [ "$MODE" = "list-backups" ]; then
        if [ ! -d "$REMOTE_BACKUP_ROOT" ]; then
            if [ "$OUTPUT_JSON" -eq 1 ]; then
                printf '{"tool":"aura-tv-tuneup","mode":"list-backups","status":"ok","backups":[]}\n'
            else
                printf 'No backups found in %s\n' "$REMOTE_BACKUP_ROOT"
            fi
            return 0
        fi
        if [ "$OUTPUT_JSON" -eq 1 ]; then
            ls -1 "$REMOTE_BACKUP_ROOT" 2>/dev/null | grep -v '^LATEST$' | sort > "$WORKDIR/bks.txt"
            printf '{"tool":"aura-tv-tuneup","mode":"list-backups","status":"ok","backup_root":"%s","backups":' "$REMOTE_BACKUP_ROOT"
            print_json_string_array "$WORKDIR/bks.txt"
            printf '}\n'
        else
            printf 'Backups in %s:\n' "$REMOTE_BACKUP_ROOT"
            ls -1 "$REMOTE_BACKUP_ROOT" 2>/dev/null | grep -v '^LATEST$' | sort | while IFS= read -r b; do
                printf '  %s/%s/restore.sh\n' "$REMOTE_BACKUP_ROOT" "$b"
            done
        fi
        return 0
    fi

    if [ "$MODE" = "restore" ]; then
        target_restore="$RESTORE_PATH"
        if [ -d "$target_restore" ] && [ -f "$target_restore/restore.sh" ]; then
            target_restore="$target_restore/restore.sh"
        fi
        [ -f "$target_restore" ] || die "Restore script not found: $target_restore"
        if [ "$OUTPUT_JSON" -eq 1 ]; then
            sh "$target_restore" >/dev/null 2>&1
            rc=$?
            printf '{"tool":"aura-tv-tuneup","mode":"restore","status":"%s","script":"%s"}\n' \
                "$([ "$rc" -eq 0 ] && echo ok || echo error)" "$(json_escape "$target_restore")"
        else
            sh "$target_restore"
            rc=$?
        fi
        return "$rc"
    fi

    if [ "$MODE" = "enable" ]; then
        if pm enable "$SINGLE_PKG" >/dev/null 2>&1; then
            if [ "$OUTPUT_JSON" -eq 1 ]; then
                printf '{"tool":"aura-tv-tuneup","mode":"enable","package":"%s","status":"ok"}\n' "$(json_escape "$SINGLE_PKG")"
            else
                printf 'Re-enabled: %s\n' "$SINGLE_PKG"
            fi
            return 0
        else
            die "Failed to re-enable package: $SINGLE_PKG"
        fi
    fi

    collect_device_facts
    build_dynamic_protections
    build_bloat_catalog
    analyze_packages

    if [ "$MODE" = "scan" ] || [ "$MODE" = "plan" ]; then
        if [ "$OUTPUT_JSON" -eq 1 ]; then
            print_scan_or_plan_json
        else
            print_scan_or_plan_human
        fi
        return 0
    fi

    if [ "$IS_TV" -eq 0 ] && [ "$ALLOW_NON_TV" -eq 0 ]; then
        die "Target device ($DEV_MANUFACTURER $DEV_MODEL) does not advertise android.software.leanback. Pass --allow-non-tv to override."
    fi

    PKGS_DISABLED_COUNT=0
    ACTIONS_APPLIED=0
    : > "$WORKDIR/disabled_now.txt"
    : > "$WORKDIR/applied_actions.txt"

    if [ "$MODE" = "disable" ]; then
        if ! list_contains "$WORKDIR/pkgs_enabled.txt" "$SINGLE_PKG"; then
            if list_contains "$WORKDIR/pkgs_disabled.txt" "$SINGLE_PKG"; then
                if [ "$OUTPUT_JSON" -eq 1 ]; then
                    printf '{"tool":"aura-tv-tuneup","mode":"disable","package":"%s","status":"already_disabled"}\n' "$(json_escape "$SINGLE_PKG")"
                else
                    printf 'Already disabled: %s\n' "$SINGLE_PKG"
                fi
                return 0
            fi
            die "Package not installed on this TV: $SINGLE_PKG"
        fi
        if ! check_safe_to_disable "$SINGLE_PKG"; then
            die "SAFETY BLOCKED disabling '$SINGLE_PKG': $BLOCK_REASON"
        fi
        init_backup_session
        if disable_package_safe "$SINGLE_PKG"; then
            PKGS_DISABLED_COUNT=1
            printf '%s|manual\n' "$SINGLE_PKG" >> "$WORKDIR/disabled_now.txt"
        else
            die "Failed to disable '$SINGLE_PKG' (ROM may restrict disabling this system package)"
        fi
        print_mutation_result
        return 0
    fi

    # --apply or --prep-aura
    init_backup_session

    while IFS='|' read -r pkg ram reason; do
        [ -n "$pkg" ] || continue
        if disable_package_safe "$pkg"; then
            PKGS_DISABLED_COUNT=$(( PKGS_DISABLED_COUNT + 1 ))
            printf '%s|safe\n' "$pkg" >> "$WORKDIR/disabled_now.txt"
        fi
    done < "$WORKDIR/safe_candidates.txt"

    if [ "$PROFILE" = "debloat" ]; then
        while IFS='|' read -r pkg ram reason; do
            [ -n "$pkg" ] || continue
            if disable_package_safe "$pkg"; then
                PKGS_DISABLED_COUNT=$(( PKGS_DISABLED_COUNT + 1 ))
                printf '%s|debloat\n' "$pkg" >> "$WORKDIR/disabled_now.txt"
            fi
        done < "$WORKDIR/debloat_candidates.txt"
    fi

    apply_system_optimizations

    if [ "$MODE" = "prep-aura" ]; then
        apply_aura_prep
    fi

    apply_optional_stock_launcher_disable

    print_mutation_result
}

# ------------------------------------------------------------------------------
# Main Entrypoint
# ------------------------------------------------------------------------------
parse_args "$@"
detect_execution_mode
if [ "$ON_DEVICE" -eq 1 ]; then
    run_on_device
else
    run_host_mode
fi
