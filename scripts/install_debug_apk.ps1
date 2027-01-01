<#
.SYNOPSIS
  Install and launch Icynigma.ai debug APK on a connected Android device or local AOSP 17 emulator.
.EXAMPLE
  .\scripts\install_debug_apk.ps1
  .\scripts\install_debug_apk.ps1 -ApkPath "C:\Downloads\app-debug.apk" -Serial "emulator-5554"
#>
param(
    [string]$ApkPath = "app\build\outputs\apk\debug\app-debug.apk",
    [string]$Serial = ""
)

$ErrorActionPreference = "Stop"
$PackageId = "com.aistudio.icynigma.rxk9qv"

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    Write-Error "adb not found on PATH. Install Android Platform-Tools and add it to PATH."
    exit 1
}

if (-not (Test-Path -LiteralPath $ApkPath)) {
    Write-Error "APK not found at '$ApkPath'. Build it with 'gradle :app:assembleDebug' or pass -ApkPath."
    exit 1
}

Write-Host "=== ADB Devices ==="
adb devices -l

$onlineDevices = @(adb devices | Select-Object -Skip 1 | ForEach-Object {
    if ($_ -match "^(\S+)\s+device$") { $Matches[1] }
})

if ($Serial) {
    if ($onlineDevices -notcontains $Serial) {
        Write-Error "Requested device '$Serial' is not online/authorized in ADB."
        exit 1
    }
} elseif ($onlineDevices.Count -eq 0) {
    Write-Error "No authorized Android device or emulator found. Enable USB debugging, start a local AOSP 17 emulator, or run 'adb connect <ip>:<port>'."
    exit 1
} elseif ($onlineDevices.Count -gt 1) {
    Write-Error ("Multiple devices connected. Re-run with -Serial <id>. Found: " + ($onlineDevices -join ", "))
    exit 1
} else {
    $Serial = $onlineDevices[0]
}

Write-Host "Installing '$ApkPath' onto '$Serial'..."
adb -s $Serial install -r $ApkPath
if ($LASTEXITCODE -ne 0) {
    Write-Error "adb install failed with exit code $LASTEXITCODE."
    exit $LASTEXITCODE
}

Write-Host "Launching '$PackageId' on '$Serial'..."
adb -s $Serial shell monkey -p $PackageId -c android.intent.category.LAUNCHER 1 | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Error "App launch failed with exit code $LASTEXITCODE."
    exit $LASTEXITCODE
}

Write-Host "=== RESULT ==="
Write-Host "Device ID : $Serial"
Write-Host "APK Path  : $ApkPath"
Write-Host "Install   : SUCCESS"
Write-Host "Launch    : SUCCESS ($PackageId)"
