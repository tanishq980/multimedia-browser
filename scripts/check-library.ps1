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
Invoke-AuroraTap 'nav_more'
$before = (Get-AuroraNode 'am_queue').text
Invoke-AuroraTap 'am_queue'
$addedForTest = $false
if ((Get-AuroraNode 'qFinish').enabled -ne 'true') {
    $addedForTest = $true
    Invoke-AuroraTap 'qAdd'
    $null = Get-AuroraNode 'qInput'
    adb shell input text AuroraDraftCheck
    if ($LASTEXITCODE -ne 0) { throw 'Could not enter draft' }
    if ((Get-AuroraNode 'qInput').text -ne 'AuroraDraftCheck') { throw 'Draft input failed' }
    Invoke-AuroraTap 'button1'
}
Invoke-AuroraTap 'qFinish'
$null = Get-AuroraNode 'moodName'
$null = Get-AuroraNode 'moodPicker'
Invoke-AuroraTap 'button2'
$null = Get-AuroraNode 'qTitle'
if ($addedForTest) { Invoke-AuroraTap 'qUndo' }
Invoke-AuroraTap 'qCancel'
Invoke-AuroraTap 'nav_more'
$after = (Get-AuroraNode 'am_queue').text
Invoke-AuroraTap 'am_close'
if ($before -ne $after) { throw 'Temporary queue count changed' }
Invoke-AuroraTap 'nav_library'
$null = Get-AuroraNode 'button2'
Invoke-AuroraTap 'button2'
$null = Get-AuroraNode 'nav_library'
Write-Host 'PASS: Save prompt cancelled, queue count unchanged, Library opened and closed.' -ForegroundColor Green
