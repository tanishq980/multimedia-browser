[CmdletBinding()]
param([string]$Apk="$env:USERPROFILE\Downloads\Sound-1.0.0-rc1-20261228-191537.apk")
$ErrorActionPreference='Stop'
$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{'D:\Android\Sdk'}
if(!(Test-Path -LiteralPath $Apk)){throw "Missing signed APK: $Apk"}
if((Get-Item -LiteralPath $Apk).Length -ne 2554290){throw 'Unexpected build size. Check the original RC1 artifact.'}
$hash=(Get-FileHash -LiteralPath $Apk -Algorithm SHA256).Hash
if(!(Test-Path -LiteralPath "$Apk.sha256") -or $hash -ne ([IO.File]::ReadAllText("$Apk.sha256")).Trim()){throw 'Checksum missing or different. Check the signing output.'}
$verify=& (Join-Path $sdk 'build-tools\36.0.0\apksigner.bat') verify --print-certs $Apk
if($LASTEXITCODE -ne 0 -or !(($verify -join ' ') -match 'certificate SHA-256 digest: 39e3147186897367dd45b1ecc67bf2dff964c6afab81221b32cd24e6c4465d98')) {throw 'APK verification or signer match failed.'}
$folder=Join-Path $env:USERPROFILE ('Downloads\Sound-RC1-review-'+[guid]::NewGuid().ToString().Substring(0,8))
New-Item -ItemType Directory -Path $folder | Out-Null
$name='Sound-1.0.0-rc1.apk'
Copy-Item -LiteralPath $Apk -Destination (Join-Path $folder $name)
"$hash  $name" | Set-Content -Encoding ascii (Join-Path $folder "$name.sha256")
Copy-Item -LiteralPath (Join-Path $PSScriptRoot '..\docs\RC1-NOTES.md') -Destination $folder
Write-Host "PASS | RC1 signature and checksum | $folder"
Write-Host 'No upload or Git changes made by the packaging script.'
