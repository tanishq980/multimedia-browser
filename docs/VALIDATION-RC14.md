# RC14 validation and delivery

[Overview](../README.md) · [Architecture](SOUND-ARCHITECTURE.md) · [Workflow](../.github/workflows/sound-debug.yml)

## Evidence

| Observation | Result | Scope |
| --- | --- | --- |
| RC14 signed APK | 2.50 MiB rounded | Local file Sound-1.0.0-rc14-20261229-183534.apk. Installed storage and cache are separate. |
| Offline Java checks | 228 checks across six suites | Reference build with the 61-check phrase suite. Confirm the exact count for a different source revision. |
| Earlier mobile smoke test | 794 ms cold launch and 96,715 KiB process PSS | OnePlus Nord CE3 Lite, early 1.09 MiB debug APK. Historical observation only. |
| RC1 phone UI | 10 checks passed across runs | Debug build with retries after USB interruptions. |
| RC14 launch time, PSS and signed UI suite | Pending measurements | Record on the signed candidate before drawing performance conclusions. |

## Reproduce the logic checks

Run from the project root on Windows with a JDK. The local script writes reports under D:\Sound\Reports.

```powershell
git rev-parse --short HEAD
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\test-offline.ps1
```

Reference output grouped by suite

| Playback | Browser | Voice | Phrase | Track | Studio |
| ---: | ---: | ---: | ---: | ---: | ---: |
| 30 | 75 | 14 | 61 | 15 | 33 |

A silence case also ran. Voice logic checks do not measure microphone pickup or real-world recognition.

## Measure a signed build

Save drafts and stop playback first. Use one authorized USB phone with the candidate installed. The launch command stops the app before restarting it. Check the installed version and keep the device unlocked on Home.

```powershell
adb -d shell dumpsys package com.multimediabrowser | Select-String 'versionName='
adb -d shell am start -W -S -n com.multimediabrowser/.MainActivity
Start-Sleep -Seconds 10
adb -d shell dumpsys meminfo com.multimediabrowser | Select-String 'TOTAL PSS:'
```

Repeat five times under the same conditions. Report the median TotalTime in milliseconds and median TOTAL PSS in KiB, along with the phone model, Android build and WebView version. Measure the web player separately after 60 seconds of playback. The app process figure may exclude separate renderer processes.

## From commit to APK

On eligible public repository pushes to main or feature branches, GitHub Actions runs SoundChecks and BrowserChecks on Ubuntu with JDK 21. The workflow also supports manual dispatch. A documentation-only change may skip the build.

Gradle builds the debug APK with two workers. The workflow rejects files at or above 50,000,000 bytes and retains the APK and SHA-256 checksum for three days. The workflow has read-only repository access. Release signing and publication remain manual. Verify the signed file separately before sharing it.

## Remaining acceptance tests

- [ ] Spotify and Apple Music separately — sign in, play a full track if eligible, try pause and seek, reopen the app and check session persistence. Note any handoff to a native app.
- [ ] Switch services during playback and check for overlapping audio. Lock and unlock the phone and record interruptions.
- [ ] Local Music — use two files, test repeat, per-track EQ, LRC timing and a one-minute Night fade. Verify brightness restoration.
- [ ] Save and discard separate temporary queues. Confirm that only the saved list appears in the library.
- [ ] Pair the phone with a TV on the same network. Check remote focus, Back, search, dimming and supported player actions.
- [ ] Sync Room — start with one guest, then try four. Record drift and recovery after a guest disconnects.
- [ ] Voice is deferred. Check wired headset and phone mic separately before advertising hands-free operation.

For each result include the RC, device, expected behavior, actual behavior and reproduction steps. Remove personal data before attaching evidence.
