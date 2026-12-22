<#
.SYNOPSIS
    Windows PowerShell wrapper for Aura TV Tune-Up (tools/aura-tv-tuneup.sh).

.DESCRIPTION
    Pushes tools/aura-tv-tuneup.sh (normalized to LF line endings) onto an Android TV
    over ADB, runs the requested scan/plan/apply/prep-aura/restore/disable/enable action
    in a single fast on-device session, and automatically pulls rollback scripts into
    ./tv-backups/ on Windows. Compatible with Windows PowerShell 5.1 and PowerShell 7+.

.EXAMPLE
    .\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action scan
.EXAMPLE
    .\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action scan -Json
.EXAMPLE
    .\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action apply -Profile safe
.EXAMPLE
    .\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action prep-aura -ApkPath .\app\build\outputs\apk\release\app-release.apk
.EXAMPLE
    .\tools\aura-tv-tuneup.ps1 -Target 192.168.1.50:5555 -Action restore -RestorePath .\tv-backups\restore-MiTV-MOOQ2-20261222-120000.sh
#>
[CmdletBinding()]
param(
    [string]$Target = "",

    [ValidateSet("scan", "plan", "apply", "prep-aura", "restore", "disable", "enable", "list-backups")]
    [string]$Action = "scan",

    [ValidateSet("safe", "debloat")]
    [string]$Profile = "safe",

    [switch]$Json,
    [switch]$DisableStockLauncher,
    [switch]$KeepAnimations,
    [switch]$SkipCacheTrim,
    [switch]$AllowNonTv,

    [string]$ApkPath = "",
    [string]$RestorePath = "",
    [string]$Package = "",
    [string]$AltLauncher = "com.auratv.launcher",
    [string[]]$Keep = @(),

    [ValidateSet("0", "0.0", "0.25", "0.5", "0.75", "1", "1.0", "1.5", "2", "2.0")]
    [string]$AnimScale = "0.5",

    [string]$BackupDir = ".\tv-backups",
    [string]$AdbPath = ""
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$RemoteScriptPath = "/data/local/tmp/aura-tv-tuneup.sh"
$RemoteBackupRoot = "/data/local/tmp/aura-tuneup-backups"

function Resolve-AdbExecutable {
    param([string]$ExplicitPath)
    if ($ExplicitPath -and (Test-Path $ExplicitPath)) {
        return (Resolve-Path $ExplicitPath).Path
    }
    $cmd = Get-Command adb -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    $candidates = @()
    if ($env:ANDROID_HOME) { $candidates += (Join-Path $env:ANDROID_HOME "platform-tools\adb.exe") }
    if ($env:ANDROID_SDK_ROOT) { $candidates += (Join-Path $env:ANDROID_SDK_ROOT "platform-tools\adb.exe") }
    if ($env:LOCALAPPDATA) { $candidates += (Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe") }

    foreach ($p in $candidates) {
        if (Test-Path $p) { return $p }
    }
    throw "adb.exe not found. Add Android platform-tools to PATH, set ANDROID_HOME, or pass -AdbPath."
}

function Test-ValidPackageName {
    param([string]$Pkg)
    if ([string]::IsNullOrWhiteSpace($Pkg)) { return $false }
    if ($Pkg -eq "android") { return $true }
    return ($Pkg -match '^[a-zA-Z0-9_]+(\.[a-zA-Z0-9_]+)+$')
}

function Invoke-AdbRaw {
    param(
        [string]$Adb,
        [string[]]$Arguments
    )
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        $out = & $Adb @Arguments 2>&1
        $code = $LASTEXITCODE
        return [pscustomobject]@{
            ExitCode = $code
            Output   = ($out | ForEach-Object { $_.ToString() })
        }
    } finally {
        $ErrorActionPreference = $prev
    }
}

function Push-LfFile {
    param(
        [string]$Adb,
        [string]$Serial,
        [string]$LocalPath,
        [string]$RemotePath
    )
    $raw = [System.IO.File]::ReadAllText($LocalPath, [System.Text.Encoding]::UTF8)
    $lf = $raw.Replace("`r`n", "`n").Replace("`r", "`n")
    $tmp = [System.IO.Path]::GetTempFileName()
    try {
        [System.IO.File]::WriteAllText($tmp, $lf, (New-Object System.Text.UTF8Encoding($false)))
        $res = Invoke-AdbRaw -Adb $Adb -Arguments @("-s", $Serial, "push", $tmp, $RemotePath)
        if ($res.ExitCode -ne 0) {
            throw ("adb push failed for {0}: {1}" -f $RemotePath, ($res.Output -join "`n"))
        }
    } finally {
        if (Test-Path $tmp) { Remove-Item $tmp -Force -ErrorAction SilentlyContinue }
    }
}

# Validate arguments
if (-not (Test-ValidPackageName $AltLauncher)) {
    throw "Invalid -AltLauncher package name: $AltLauncher"
}
if (($Action -eq "disable" -or $Action -eq "enable") -and -not (Test-ValidPackageName $Package)) {
    throw "-Action $Action requires a valid -Package name."
}
foreach ($k in $Keep) {
    if (-not (Test-ValidPackageName $k)) {
        throw "Invalid package name in -Keep: $k"
    }
}
if ($Action -eq "restore" -and [string]::IsNullOrWhiteSpace($RestorePath)) {
    throw "-Action restore requires -RestorePath."
}

$shScriptPath = Join-Path $PSScriptRoot "aura-tv-tuneup.sh"
if (-not (Test-Path $shScriptPath)) {
    throw "Cannot find core script at $shScriptPath"
}

$adb = Resolve-AdbExecutable -ExplicitPath $AdbPath

# Connect or auto-select ADB target
if (-not [string]::IsNullOrWhiteSpace($Target)) {
    if ($Target -match '^\d{1,3}(\.\d{1,3}){3}$') {
        $Target = "${Target}:5555"
    }
    if ($Target -match ':') {
        Invoke-AdbRaw -Adb $adb -Arguments @("connect", $Target) | Out-Null
    }
} else {
    $devRes = Invoke-AdbRaw -Adb $adb -Arguments @("devices")
    $connected = @()
    foreach ($line in $devRes.Output) {
        if ($line -match '^(\S+)\s+device\s*$') {
            $connected += $Matches[1]
        }
    }
    if ($connected.Count -eq 0) {
        throw "No connected ADB devices. Connect first or pass -Target <TV_IP>:5555."
    }
    if ($connected.Count -gt 1) {
        throw ("Multiple ADB devices connected ({0}). Pass -Target to pick one." -f ($connected -join ", "))
    }
    $Target = $connected[0]
}

$stateRes = Invoke-AdbRaw -Adb $adb -Arguments @("-s", $Target, "get-state")
$state = (($stateRes.Output | Where-Object { $_ -notmatch '^\*' }) -join "").Trim()
if ($state -ne "device") {
    throw "ADB target '$Target' is not ready (state: '$state'). Check Wireless/USB Debugging and RSA authorization on the TV."
}

# Optional APK install for -Action prep-aura
if ($Action -eq "prep-aura" -and -not [string]::IsNullOrWhiteSpace($ApkPath)) {
    if (-not (Test-Path $ApkPath)) {
        throw "APK file not found: $ApkPath"
    }
    $resolvedApk = (Resolve-Path $ApkPath).Path
    if (-not $Json) {
        Write-Host "[host] Installing Aura TV APK onto ${Target}: $resolvedApk"
    }
    $installRes = Invoke-AdbRaw -Adb $adb -Arguments @("-s", $Target, "install", "-r", $resolvedApk)
    if (-not $Json) {
        $installRes.Output | ForEach-Object { Write-Host $_ }
    }
    if ($installRes.ExitCode -ne 0) {
        throw ("Failed to install APK ({0}): {1}" -f $resolvedApk, ($installRes.Output -join "`n"))
    }
}

# Optional local restore script push
$remoteRestoreArg = ""
if ($Action -eq "restore") {
    if (Test-Path $RestorePath) {
        $remoteRestoreArg = "/data/local/tmp/aura-restore-input.sh"
        if (-not $Json) {
            Write-Host "[host] Pushing local restore script to TV..."
        }
        Push-LfFile -Adb $adb -Serial $Target -LocalPath (Resolve-Path $RestorePath).Path -RemotePath $remoteRestoreArg
    } else {
        $remoteRestoreArg = $RestorePath
    }
}

# Push LF-normalized core script once
Push-LfFile -Adb $adb -Serial $Target -LocalPath $shScriptPath -RemotePath $RemoteScriptPath

# Build remote shell argument string safely
$remoteParts = @("sh", $RemoteScriptPath, "--on-device", "--$Action")
if ($Action -eq "disable" -or $Action -eq "enable") {
    $remoteParts += $Package
}
if ($Action -eq "restore") {
    $remoteParts += $remoteRestoreArg
}
$remoteParts += @(
    "--profile", $Profile,
    "--alt-launcher", $AltLauncher,
    "--anim-scale", $AnimScale
)
if ($Json) { $remoteParts += "--json" }
if ($DisableStockLauncher) { $remoteParts += "--disable-stock-launcher" }
if ($KeepAnimations) { $remoteParts += "--keep-animations" }
if ($SkipCacheTrim) { $remoteParts += "--skip-cache-trim" }
if ($AllowNonTv) { $remoteParts += "--allow-non-tv" }
foreach ($k in $Keep) {
    $remoteParts += "--keep"
    $remoteParts += $k
}

# Run on TV in one fast session (single-quoted args avoid Windows/ADB splitting)
$remoteCmd = ($remoteParts | ForEach-Object { "'" + ($_ -replace "'", "'\''") + "'" }) -join " "
$prevEap = $ErrorActionPreference
$ErrorActionPreference = "Continue"
try {
    & $adb -s $Target shell $remoteCmd
    $exitCode = $LASTEXITCODE
} finally {
    $ErrorActionPreference = $prevEap
}

# Pull rollback snapshot locally after mutating actions
if ($exitCode -eq 0 -and ($Action -in @("apply", "prep-aura", "disable"))) {
    $latestRes = Invoke-AdbRaw -Adb $adb -Arguments @("-s", $Target, "shell", "cat '$RemoteBackupRoot/LATEST' 2>/dev/null")
    $latest = (($latestRes.Output | Where-Object { $_ -notmatch '^\*' }) -join "").Trim()
    if (-not [string]::IsNullOrWhiteSpace($latest)) {
        if (-not (Test-Path $BackupDir)) {
            New-Item -ItemType Directory -Path $BackupDir -Force | Out-Null
        }
        $tag = ([System.IO.Path]::GetFileName($latest)) -replace '[^a-zA-Z0-9._-]', '_'
        $localRestore = Join-Path $BackupDir "restore-${tag}.sh"
        $pullRes = Invoke-AdbRaw -Adb $adb -Arguments @("-s", $Target, "pull", "$latest/restore.sh", $localRestore)
        if ($pullRes.ExitCode -eq 0 -and -not $Json) {
            Write-Host ""
            Write-Host "[host] Pulled rollback script: $localRestore"
            Write-Host "[host] Undo anytime: .\tools\aura-tv-tuneup.ps1 -Target $Target -Action restore -RestorePath `"$localRestore`""
        }
    }
}

if ($remoteRestoreArg -eq "/data/local/tmp/aura-restore-input.sh") {
    Invoke-AdbRaw -Adb $adb -Arguments @("-s", $Target, "shell", "rm -f '$remoteRestoreArg'") | Out-Null
}

exit $exitCode
