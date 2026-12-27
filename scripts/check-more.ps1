$ErrorActionPreference = 'Stop'
$package = 'com.multimediabrowser'
function Get-AuroraNode([string]$Id) {
    $raw = (adb exec-out uiautomator dump /dev/tty) -join "`n"
    $xmlText = [regex]::Match($raw, '(?s)<hierarchy\b.*?</hierarchy>').Value
    if (!$xmlText) { throw 'Cannot read UI. Unlock phone and run again.' }
    [xml]$ui = $xmlText
    $node = $ui.SelectSingleNode("//node[@package='$package' and @resource-id='$package`:id/$Id']")
    if (!$node) { throw "Missing $Id. Keep Aurora Home visible before running this test." }
    return $node
}
function Invoke-AuroraTap([string]$Id) {
    $node = Get-AuroraNode $Id
    if ($node.bounds -notmatch '^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$') { throw 'Invalid bounds' }
    $x = [int](([int]$Matches[1]+[int]$Matches[3])/2)
    $y = [int](([int]$Matches[2]+[int]$Matches[4])/2)
    adb shell input tap $x $y
    if ($LASTEXITCODE -ne 0) { throw 'Tap failed' }
    Start-Sleep -Milliseconds 800
}
Invoke-AuroraTap 'nav_more'
$null = Get-AuroraNode 'am_switch'
Invoke-AuroraTap 'am_close'
$null = Get-AuroraNode 'nav_more'
Write-Host 'PASS: Home -> More -> Close -> Home' -ForegroundColor Green
