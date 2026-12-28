# Aurora UI helper revision 49.1
$ErrorActionPreference = 'Stop'
$package = 'com.multimediabrowser'

function Read-AuroraScreen {
    $raw = (adb exec-out uiautomator dump /dev/tty) -join "`n"
    $snapshot = [regex]::Match($raw,'(?s)<hierarchy\b.*?</hierarchy>').Value
    if (!$snapshot) { return $null }
    try { [xml]$doc = $snapshot } catch { return $null }
    return $doc
}

function Get-AuroraNode([string]$Id) {
    $rid = if ($Id -in @('button1','button2')) { "android:id/$Id" } else { "${package}:id/$Id" }
    $last = 'UI dump unavailable'
    for ($attempt = 0; $attempt -lt 4; $attempt++) {
        if ($attempt -gt 0) { Start-Sleep -Milliseconds 500 }
        $doc = Read-AuroraScreen
        if (!$doc) { continue }
        $node = $doc.SelectSingleNode("//node[@package='$package' and @resource-id='$rid']")
        if ($node) { return $node }
        $appNodes = $doc.SelectNodes("//node[@package='$package']")
        if (!$appNodes.Count) { $last = 'App not visible or phone locked'; continue }
        $ids = @($appNodes | ForEach-Object { $_.GetAttribute('resource-id') } | Where-Object { $_ -like "${package}:id/*" } | ForEach-Object { ($_ -split '/')[1] } | Select-Object -Unique -First 24)
        $last = 'Visible IDs: ' + ($ids -join ',')
        if ($Id -eq 'am_switch' -and $ids -contains 'am_queue') {
            $row = $doc.SelectSingleNode("//node[@package='$package' and @clickable='true' and starts-with(@text,'Switch platform')]")
            if ($row) { Write-Host 'Switch platform found by label inside More'; return $row }
        }
        if ($Id -like 'am_*' -and $attempt -eq 1 -and $ids -contains 'nav_more' -and $ids -contains 'provider' -and $ids -notcontains 'am_close') {
            $more = $doc.SelectSingleNode("//node[@package='$package' and @resource-id='${package}:id/nav_more']")
            if ($more) { Send-AuroraTap $more }
        }
    }
    $pidText = (adb shell pidof $package) -join ' '
    if (!$pidText) { $last = 'No app process found. Possible crash or app closed.' }
    throw "Missing $Id | $last"
}

function Send-AuroraTap($Element) {
    $bounds = $Element.GetAttribute('bounds')
    if ($bounds -notmatch '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$') { throw 'Invalid tap bounds' }
    $x = [int](([int]$Matches[1]+[int]$Matches[3])/2)
    $y = [int](([int]$Matches[2]+[int]$Matches[4])/2)
    if ($x -le 0 -or $y -le 0 -or $Element.GetAttribute('enabled') -eq 'false') { throw 'Control not available for tap' }
    adb shell input tap $x $y
    if ($LASTEXITCODE -ne 0) { throw 'Tap failed' }
    Start-Sleep -Milliseconds 550
}
function Invoke-AuroraTap([string]$Id) {
    $element = Get-AuroraNode $Id
    Send-AuroraTap $element
}
# End of Aurora UI helper

$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$state=adb get-state
if ($LASTEXITCODE -ne 0 -or "$state".Trim() -ne 'device') {throw 'Connect one unlocked phone and open Home.'}
$folder=Join-Path $env:LOCALAPPDATA ('SoundReview\'+[guid]::NewGuid().ToString())
New-Item -ItemType Directory -Path $folder -Force | Out-Null
Write-Host "Private review folder: $folder"
function Save-SoundScreen([string]$Name,[string]$Expected) {
    $null=Get-AuroraNode $Expected
    $rid=if($Expected -eq "button2"){"android:id/button2"}else{"${package}:id/$Expected"}
    $doc=Read-AuroraScreen
    if (!$doc -or !$doc.SelectSingleNode("//node[@package='$package' and @resource-id='$rid']")) {throw 'Unexpected screen. No capture.'}
    if ($doc.SelectSingleNode("//node[@password='true' or @class='android.webkit.WebView' or @class='android.widget.EditText' or @resource-id='${package}:id/linkQr']")) {throw 'Sensitive screen. No capture.'}
    if($Name -eq 'night' -and !$doc.SelectSingleNode("//node[@package='$package' and @text='Voice command']")) {throw 'Night screen not verified.'}
    $path=Join-Path $folder "$Name.png"
    $proc=New-Object System.Diagnostics.Process
    $proc.StartInfo.FileName='adb.exe'
    $proc.StartInfo.Arguments='exec-out screencap -p'
    $proc.StartInfo.UseShellExecute=$false
    $proc.StartInfo.RedirectStandardOutput=$true
    $null=$proc.Start()
    $stream=[IO.File]::Create($path)
    try { $proc.StandardOutput.BaseStream.CopyTo($stream) } finally { $stream.Dispose() }
    $proc.WaitForExit()
    $bytes=[IO.File]::ReadAllBytes($path)
    if ($proc.ExitCode -ne 0 -or $bytes.Length -lt 1000 -or [BitConverter]::ToString($bytes,0,8) -ne '89-50-4E-47-0D-0A-1A-0A') {throw 'Incomplete PNG. Check USB.'}
    $proc.Dispose()
}
Save-SoundScreen 'home' 'dockPlayer'
Invoke-AuroraTap 'nav_more'
Save-SoundScreen 'settings' 'am_switch'
Invoke-AuroraTap 'am_close'
Invoke-AuroraTap 'dockPlayer'
Save-SoundScreen 'player' 'localOpen'
Invoke-AuroraTap 'nightControl'
Save-SoundScreen 'night' 'button2'
Invoke-AuroraTap 'button2'
Invoke-AuroraTap 'localExit'
Start-Process explorer.exe -ArgumentList ('"'+$folder+'"')
$answer=Read-Host 'Review all PNGs for notifications and personal info. Type INCLUDE to copy all four into the repo, or Enter to keep private'
if ($answer -cne 'INCLUDE') {Write-Host 'Kept private. README unchanged.'; return}
$readme=Join-Path $root 'README.md'
$body=[IO.File]::ReadAllText($readme)
if (!$body.Contains('<!-- SOUND_GALLERY -->')) { throw 'No gallery placeholder. Review files kept locally.' }
$dest=Join-Path $root 'docs\screens-rc1'
if(Test-Path $dest){throw 'Existing gallery preserved.'}
New-Item -ItemType Directory -Path $dest | Out-Null
$images=@()
foreach($name in @('home','player','night','settings')){
    Copy-Item -LiteralPath (Join-Path $folder "$name.png") -Destination $dest
    $images+='<img src="docs/screens-rc1/'+$name+'.png" width="23%" alt="sound. '+$name+'">'
}
$gallery='<p align="center">'+($images -join ' ')+'</p>'
[IO.File]::WriteAllText($readme,$body.Replace('<!-- SOUND_GALLERY -->',$gallery))
Write-Host 'Gallery ready locally. No commit or push performed.'
