param([switch]$Install)
$ErrorActionPreference='Stop'
$package='com.multimediabrowser'
$state=adb get-state
if ($LASTEXITCODE -ne 0 -or "$state".Trim() -ne 'device') { throw 'Connect one unlocked phone.' }
if ($Install) {
    $apk=Get-Item (Join-Path $PSScriptRoot '..\app\build\outputs\apk\debug\app-debug.apk')
    if ($apk.Length -ge 50000000) { throw 'APK exceeds budget' }
    adb install --no-streaming -r $apk.FullName
    if ($LASTEXITCODE -ne 0) { throw 'APK install failed' }
}
function Start-SoundHome {
    $launch=adb shell am start -W -S -n com.multimediabrowser/.MainActivity
    if ($LASTEXITCODE -ne 0 -or !($launch -match 'Status: ok')) { throw ($launch -join ' ') }
    Start-Sleep -Milliseconds 1200
}
Start-SoundHome
[void](Read-Host 'Finish local profile setup or choose guest. When Home is visible, press Enter here to run 10 tests')
function Test-SoundConnection {
    $connected = adb devices
    return (@($connected | Where-Object { $_ -match '^\S+\s+device$' }).Count -eq 1)
}
$failed=@()
$checks=@('check-hub','check-more','check-queue','check-library','check-controls','check-screen','check-music','check-room','check-night','check-glass')
foreach($name in $checks) {
    Write-Host "Checking $name"
    for ($attempt=1; $attempt -le 2; $attempt++) {
        try {
            if (!(Test-SoundConnection)) { throw 'Device unavailable' }
            Start-SoundHome
            & (Join-Path $PSScriptRoot "$name.ps1")
            break
        } catch {
            $reason=$_.Exception.Message
            if ($attempt -eq 2) {
                $failed+=$name
                Write-Warning "FAIL | $name | $reason"
                break
            }
            Write-Warning "First attempt failed | $name | $reason. Retrying from Home."
            Start-Sleep -Seconds 2
            for ($n=0; $n -lt 15; $n++) {
                if (Test-SoundConnection) { break }
                Start-Sleep -Seconds 2
            }
            if (!(Test-SoundConnection)) { throw 'Reconnect one unlocked phone and rerun sound-test.ps1' }
        }
    }
}
Start-SoundHome
if ($failed.Count) { throw ('Failed checks: '+ ($failed -join ', ')) }
Write-Host 'PASS | 10 UI checks. Actual playback, audio effects, login and multi-device sync require manual verification.' -ForegroundColor Green
