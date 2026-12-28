$ErrorActionPreference = "Stop"
Set-Location "$PSScriptRoot\.."

$apk = "app\build\outputs\apk\debug\app-debug.apk"
$package = "com.multimediabrowser"

Write-Host "Building application..." -ForegroundColor Cyan

.\gradlew.bat assembleDebug

if ($LASTEXITCODE -ne 0) {
    throw "Build failed"
}

$bytes = (Get-Item $apk).Length
$size = [math]::Round($bytes / 1MB, 2)

Write-Host "APK Size: $size MiB" -ForegroundColor Green

if ($bytes -ge 50000000) {
    throw "APK exceeds size budget"
}

adb get-state

if ($LASTEXITCODE -ne 0) {
    throw "Check device connection"
}

adb install --no-streaming -r $apk

if ($LASTEXITCODE -ne 0) {
    throw "Installation failed"
}

adb shell am force-stop $package

adb shell am start -W -n "$package/.MainActivity"

if ($LASTEXITCODE -ne 0) {
    throw "Launch failed"
}

Start-Sleep -Seconds 4

$appProcess = adb shell pidof $package

if (-not $appProcess) {
    adb logcat -b crash -d -t 40
    throw "App process not running"
}

Write-Host "Memory Report" -ForegroundColor Cyan

adb shell dumpsys meminfo $package |
    Select-String "TOTAL PSS|Activities:|WebViews:"

Write-Host "Smoke test passed!" -ForegroundColor Green