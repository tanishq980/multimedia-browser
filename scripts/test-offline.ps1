$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$run=Join-Path 'D:\Sound\Reports' ('offline-'+[guid]::NewGuid().ToString())
New-Item -ItemType Directory -Path $run -Force | Out-Null
$java=if($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")){"$env:JAVA_HOME\bin\java.exe"}elseif(Test-Path 'D:\Program Files\Java\jdk-21.0.11\bin\java.exe'){'D:\Program Files\Java\jdk-21.0.11\bin\java.exe'}else{'java.exe'}
$src=Join-Path $root 'app\src\main\java\com\multimediabrowser\PlaybackRules.java'
$test=Join-Path $root 'checks\SoundChecks.java'
$rules=Join-Path $root 'app\src\main\java\com\multimediabrowser\BrowserRules.java'
$checks=Join-Path $root 'checks\BrowserChecks.java'
& $java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d $run $src $test $rules $checks
if($LASTEXITCODE -ne 0){throw 'Compiler failed. Use JDK 21.'}
& $java -cp $run SoundChecks | Tee-Object -FilePath (Join-Path $run 'results.txt')
if($LASTEXITCODE -ne 0){throw 'Offline check failed.'}
& $java -cp $run BrowserChecks | Tee-Object -FilePath (Join-Path $run 'browser.txt')
if($LASTEXITCODE -ne 0){throw 'Browser checks failed.'}
Write-Host "Results: $run\results.txt"
