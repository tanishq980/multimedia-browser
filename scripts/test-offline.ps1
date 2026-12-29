$ErrorActionPreference='Stop'
$root=(Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$run=Join-Path 'D:\Sound\Reports' ('offline-'+[guid]::NewGuid().ToString())
New-Item -ItemType Directory -Path $run -Force | Out-Null
$java=if($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\java.exe")){"$env:JAVA_HOME\bin\java.exe"}elseif(Test-Path 'D:\Program Files\Java\jdk-21.0.11\bin\java.exe'){'D:\Program Files\Java\jdk-21.0.11\bin\java.exe'}else{'java.exe'}
$src=Join-Path $root 'app\src\main\java\com\multimediabrowser\PlaybackRules.java'
$test=Join-Path $root 'checks\SoundChecks.java'
$rules=Join-Path $root 'app\src\main\java\com\multimediabrowser\BrowserRules.java'
$checks=Join-Path $root 'checks\BrowserChecks.java'
$voice=Join-Path $root 'app\src\main\java\com\multimediabrowser\VoiceRules.java'
$wake=Join-Path $root 'app\src\main\java\com\multimediabrowser\WakeShape.java'
$voiceChecks=Join-Path $root 'checks\VoiceChecks.java'
$gate=Join-Path $root 'app\src\main\java\com\multimediabrowser\PhraseGate.java'
$phrases=Join-Path $root 'checks\PhraseChecks.java'
$track=Join-Path $root 'app\src\main\java\com\multimediabrowser\browser\TrackRules.java'
$trackChecks=Join-Path $root 'checks\TrackChecks.java'
$studio=Join-Path $root 'app\src\main\java\com\multimediabrowser\StudioRules.java'
$studioChecks=Join-Path $root 'checks\StudioChecks.java'
& $java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -d $run $src $test $rules $checks $voice $wake $voiceChecks $gate $phrases $track $trackChecks $studio $studioChecks
if($LASTEXITCODE -ne 0){throw 'Compiler failed. Use JDK 21.'}
& $java -cp $run SoundChecks | Tee-Object -FilePath (Join-Path $run 'results.txt')
if($LASTEXITCODE -ne 0){throw 'Offline check failed.'}
& $java -cp $run BrowserChecks | Tee-Object -FilePath (Join-Path $run 'browser.txt')
if($LASTEXITCODE -ne 0){throw 'Browser checks failed.'}
& $java -cp $run VoiceChecks | Tee-Object -FilePath (Join-Path $run 'voice.txt')
if($LASTEXITCODE -ne 0){throw 'Voice checks failed.'}
& $java -cp $run PhraseChecks
if($LASTEXITCODE -ne 0){throw 'Phrase tests failed.'}
& $java -cp $run TrackChecks
if($LASTEXITCODE -ne 0){throw 'Track tests failed.'}
& $java -cp $run StudioChecks
if($LASTEXITCODE -ne 0){throw 'Studio tests failed.'}
Write-Host "Results: $run\results.txt"
