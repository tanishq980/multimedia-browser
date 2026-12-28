$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$stage = 'Device connection'
try {
    $state = adb get-state
    if ($LASTEXITCODE -ne 0 -or "$state".Trim() -ne 'device') { throw 'Connect one unlocked phone and allow debugging.' }
    $stage = 'Debug build'
    & .\gradlew.bat assembleDebug
    if ($LASTEXITCODE -ne 0) { throw 'Gradle failed' }
    $apk = Get-Item 'app\build\outputs\apk\debug\app-debug.apk'
    $size = [math]::Round($apk.Length / 1MB, 3)
    if ($apk.Length -ge 50000000) { throw 'APK reached the 50 MB limit' }
    $stage = 'APK install'
    adb install --no-streaming -r $apk.FullName
    if ($LASTEXITCODE -ne 0) { throw 'Install failed' }
    $stage = 'App launch'
    adb shell am force-stop com.multimediabrowser
    if ($LASTEXITCODE -ne 0) { throw 'Cannot restart app' }
    $launch = adb shell am start -W -n com.multimediabrowser/.MainActivity
    if ($LASTEXITCODE -ne 0 -or !($launch -match 'Status: ok')) { throw ($launch -join ' ') }
    Start-Sleep -Seconds 3
    $mem = adb shell dumpsys meminfo com.multimediabrowser
    if (!($mem -match 'TOTAL PSS:')) { throw 'No memory report. Check app launch.' }
    foreach ($test in @('check-more','check-queue','check-library','check-controls')) {
        $stage = $test
        Write-Host "Running $test..."
        & (Join-Path $PSScriptRoot "$test.ps1")
    }
    Write-Host ($launch -match 'TotalTime:' | Out-String)
    Write-Host ($mem -match 'TOTAL PSS:' | Out-String)
    Write-Host "PASS | $size MiB | Build + launch + 4 UI checks" -ForegroundColor Green
} catch {
    Write-Host "FAIL | $stage | $($_.Exception.Message)" -ForegroundColor Red
    throw
}
