[CmdletBinding()]
param([string]$KeyStore = "$env:USERPROFILE\.sound-keys\release.p12")
$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot\..").Path
Set-Location $root
$KeyStore=[IO.Path]::GetFullPath($KeyStore)
if ($KeyStore.StartsWith($root+'\',[StringComparison]::OrdinalIgnoreCase)) { throw 'Keep signing keys outside the project.' }
$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{'D:\Android\Sdk'}
$tools=Join-Path $sdk 'build-tools\36.0.0'
$signer=Join-Path $tools 'apksigner.bat'
$align=Join-Path $tools 'zipalign.exe'
foreach($path in @($align,$signer)) { if(!(Test-Path -LiteralPath $path)){throw "Missing tool $path"} }
& .\gradlew.bat :app:assembleRelease --max-workers=2 --console=plain
if($LASTEXITCODE -ne 0){throw 'Release build failed'}
$unsigned=Get-Item 'app\build\outputs\apk\release\app-release-unsigned.apk'
if(!(Test-Path -LiteralPath $KeyStore)){
    New-Item -ItemType Directory -Force -Path (Split-Path $KeyStore) | Out-Null
    Write-Host "Creating a local key at $KeyStore. Use a unique password. Keep a private offline backup of the key and password."
    & keytool -genkeypair -keystore $KeyStore -storetype PKCS12 -alias sound -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=Sound Android'
    if($LASTEXITCODE -ne 0){throw 'Key setup failed'}
}
$dir=Join-Path $env:TEMP ('SoundSign-'+[guid]::NewGuid().ToString())
New-Item -ItemType Directory -Path $dir | Out-Null
$aligned=Join-Path $dir 'aligned.apk'
$signed=Join-Path $dir 'signed.apk'
& $align -p 4 $unsigned.FullName $aligned
if($LASTEXITCODE -ne 0){throw 'Alignment failed'}
& $signer sign --ks $KeyStore --ks-key-alias sound --out $signed $aligned
if($LASTEXITCODE -ne 0){throw 'Signing failed'}
& $signer verify --verbose --print-certs $signed
if($LASTEXITCODE -ne 0){throw 'Signature check failed'}
if((Get-Item $signed).Length -ge 50000000){throw 'Size limit reached'}
$out=Join-Path $env:USERPROFILE ('Downloads\Sound-1.0.0-rc1-'+(Get-Date -Format 'yyyyMMdd-HHmmss')+'.apk')
Copy-Item -LiteralPath $signed -Destination $out
(Get-FileHash -LiteralPath $out -Algorithm SHA256).Hash | Set-Content -Encoding ascii "$out.sha256"
Write-Host "Signed candidate: $out"
